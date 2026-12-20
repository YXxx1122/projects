"""读 mapping.csv + 后端 chat-logs/{conversationId}.json，构造 LLMTestCase 跑 DeepEval。
串行执行（每次 1 条 case，max_concurrent=1）+ 429 自动休息 60s 重试 + 结果落盘日志。
"""
from __future__ import annotations

import csv
import importlib
import json
import os
import time
from pathlib import Path

import litellm
from deepeval import evaluate
from deepeval.evaluate import AsyncConfig, ErrorConfig
from deepeval.metrics import (
    AnswerRelevancyMetric,
    TaskCompletionMetric,
    ToolCorrectnessMetric,
)
from deepeval.models import LiteLLMModel
from deepeval.test_case import LLMTestCase, ToolCall
from dotenv import load_dotenv

litellm.suppress_debug_info = True
litellm.num_retries = 0
os.environ["OPENAI_MAX_RETRIES"] = "0"

# 过滤 DeepEval 启动横幅刷屏
import builtins
_orig_print = builtins.print
def _quiet_print(*args, **kwargs):
    text = " ".join(str(a) for a in args)
    if "You're running DeepEval" in text:
        return
    _orig_print(*args, **kwargs)
builtins.print = _quiet_print

# 加载上一层的 .env
load_dotenv(Path(__file__).resolve().parent.parent / ".env")

EVAL_DIR = Path(os.getenv("EVAL_LOG_DIR", "./eval-logs"))
BACKEND_CHAT_LOG_DIR = Path(os.getenv("BACKEND_CHAT_LOG_DIR", "../../backend/chat-logs"))
DATASET_MODULE = os.getenv("DATASET", "dataset.dataset_A")
MAPPING_FILE = EVAL_DIR / os.getenv("MAPPING_FILE", "mapping_A.csv")
ZHIPU_API_KEY = os.getenv("ZHIPU_API_KEY", "")
REPORT_LOG = EVAL_DIR / os.getenv("REPORT_LOG", "eval_report.log")

MAX_RETRIES = 5
RETRY_SLEEP_SEC = 60


def load_goldens():
    mod = importlib.import_module(DATASET_MODULE)
    return list(mod.dataset.goldens)


def parse_backend_log(conv_id: str) -> dict:
    path = BACKEND_CHAT_LOG_DIR / f"{conv_id}.json"
    if not path.exists():
        return {"tools_called": [], "final_answer": "", "found": False}

    try:
        raw = json.loads(path.read_text(encoding="utf-8"))
    except Exception:
        return {"tools_called": [], "final_answer": "", "found": False}

    tools_called = []
    final_answer = ""
    for item in raw:
        if item.get("role") == "assistant":
            if item.get("tools_called"):
                for tc in item["tools_called"]:
                    params = tc.get("input_parameters", "{}")
                    if isinstance(params, str):
                        try:
                            params = json.loads(params)
                        except json.JSONDecodeError:
                            params = {}
                    tools_called.append(ToolCall(name=tc["name"], input_parameters=params))
            elif item.get("content"):
                final_answer = item["content"]

    if not final_answer.strip():
        return {"tools_called": tools_called, "final_answer": "", "found": False}

    return {"tools_called": tools_called, "final_answer": final_answer, "found": True}


def build_judge() -> LiteLLMModel:
    return LiteLLMModel(
        # model 名要和 vLLM 启动时的 --served-model-name 完全一致
        # 如果你 vLLM 没传 --served-model-name，默认就是模型路径名
        model=os.getenv("JUDGE_MODEL", "openai/llama-judge"),   # 或 "openai/./models/GLM-4.7-Flash-AWQ-4bit"
        api_key="EMPTY",
        api_base=os.getenv("JUDGE_API_BASE", ""),
        temperature=0,
    )

# def build_judge() -> LiteLLMModel:
#     return LiteLLMModel(
#         model="openai/glm-4.7-flash",
#         api_key=ZHIPU_API_KEY,
#         api_base="https://open.bigmodel.cn/api/paas/v4",
#         temperature=0,
#     )


def is_rate_limit_error(exc: Exception) -> bool:
    msg = str(exc).lower()
    return (
        "ratelimit" in msg
        or "429" in msg
        or "速率限制" in msg
        or "访问量过大" in msg
    )


def format_report_block(case_idx: int, tc: LLMTestCase, test_result) -> str:
    """把 evaluate 返回的 test_result 格式化成类似控制台树形的文本。"""
    lines = []
    lines.append("=" * 80)
    lines.append(f"test_case_{case_idx}")
    lines.append(f"  Input:           {tc.input}")
    lines.append(f"  Actual Output:   {tc.actual_output}")
    lines.append(f"  Expected Output: {tc.expected_output}")
    lines.append("  Metrics:")
    lines.append(f"    {'Status':<8} {'Metric':<22} {'Score':<8} {'Threshold':<10} Reason")
    lines.append("    " + "-" * 72)

    metrics_data = getattr(test_result, "metrics_data", None) or []
    for md in metrics_data:
        name = getattr(md, "name", "unknown")
        score = getattr(md, "score", None)
        threshold = getattr(md, "threshold", None)
        success = getattr(md, "success", None)
        reason = (getattr(md, "reason", "") or "").replace("\n", " ")
        err = getattr(md, "error", None)

        if err:
            status = "ERROR"
            score_str = "N/A"
        else:
            status = "PASS" if success else "FAIL"
            score_str = "N/A" if score is None else f"{score:.2f}"
        th_str = "" if threshold is None else f"{threshold}"

        lines.append(f"    {status:<8} {name:<22} {score_str:<8} {th_str:<10} {reason}")
    lines.append("")
    return "\n".join(lines)


def main():
    goldens = load_goldens()
    if not MAPPING_FILE.exists():
        raise FileNotFoundError(f"找不到映射文件: {MAPPING_FILE.resolve()}")

    cases = []
    skipped = 0
    with MAPPING_FILE.open(encoding="utf-8") as f:
        reader = csv.DictReader(f)
        for row in reader:
            idx = int(row["index"])
            conv_id = row["conversation_id"]
            if idx >= len(goldens):
                continue
            g = goldens[idx]

            parsed = parse_backend_log(conv_id)
            if not parsed["found"]:
                print(f"WARN: log not found or empty for conv {conv_id} (index={idx}), skip")
                skipped += 1
                continue

            cases.append(LLMTestCase(
                input=g.input,
                actual_output=parsed["final_answer"],
                expected_output=g.expected_output,
                tools_called=parsed["tools_called"],
                expected_tools=list(g.expected_tools or []),
            ))

    print(f"Built {len(cases)} test cases (skipped {skipped} invalid/missing logs)", flush=True)
    if not cases:
        print("没有可用的测试用例，退出。请检查 BACKEND_CHAT_LOG_DIR 和 MAPPING_FILE 路径。")
        return

    REPORT_LOG.parent.mkdir(parents=True, exist_ok=True)
    judge = build_judge()

    # ToolCorrectness 不需要 LLM 生成 reason，关掉 include_reason 省配额
    metrics = [
        ToolCorrectnessMetric(threshold=0.8, include_reason=False, model=judge, async_mode=False),
        TaskCompletionMetric(threshold=0.7, include_reason=True, model=judge, async_mode=False),
        AnswerRelevancyMetric(threshold=0.7, include_reason=True, model=judge, async_mode=False),
    ]

    with REPORT_LOG.open("w", encoding="utf-8") as report_fp:
        header = (
            f"DeepEval Evaluation Report\n"
            f"Generated at: {time.strftime('%Y-%m-%d %H:%M:%S')}\n"
            f"Dataset: {DATASET_MODULE}\n"
            f"Mapping: {MAPPING_FILE}\n"
            f"Cases: {len(cases)}\n"
        )
        print(header, flush=True)
        report_fp.write(header + "\n")
        report_fp.flush()

        for i, tc in enumerate(cases):
            print(f"\n===== Case {i + 1}/{len(cases)}: {tc.input[:60]} =====", flush=True)

            attempt = 0
            while True:
                attempt += 1
                try:
                    results = evaluate(
                        test_cases=[tc],
                        metrics=metrics,
                        async_config=AsyncConfig(
                            run_async=True,
                            max_concurrent=1,
                            throttle_value=5,
                        ),
                        error_config=ErrorConfig(ignore_errors=True),
                    )
                    # DeepEval 的 evaluate 返回 EvaluationResult(test_results=[...])
                    test_results = getattr(results, "test_results", None) or []
                    if test_results:
                        block = format_report_block(i, tc, test_results[0])
                        print(block, flush=True)
                        report_fp.write(block + "\n")
                        report_fp.flush()

                    # 检查这一条里是不是有 metric 因为 429 变成 error，有的话退避重试
                    has_rate_err = False
                    for tr in test_results:
                        for md in (getattr(tr, "metrics_data", None) or []):
                            err = getattr(md, "error", None)
                            if err and is_rate_limit_error(Exception(str(err))):
                                has_rate_err = True
                    if has_rate_err and attempt < MAX_RETRIES:
                        print(
                            f"[case {i}] 检测到限流错误，休息 {RETRY_SLEEP_SEC}s 后重试 "
                            f"(第 {attempt}/{MAX_RETRIES} 次)...",
                            flush=True,
                        )
                        time.sleep(RETRY_SLEEP_SEC)
                        continue

                    print(f"Case {i + 1} done.", flush=True)
                    break
                except Exception as e:
                    if is_rate_limit_error(e) and attempt < MAX_RETRIES:
                        print(
                            f"[case {i}] 触发限流 (第 {attempt}/{MAX_RETRIES} 次)，"
                            f"休息 {RETRY_SLEEP_SEC}s 后重试...",
                            flush=True,
                        )
                        time.sleep(RETRY_SLEEP_SEC)
                        continue
                    print(f"Case {i + 1} failed: {type(e).__name__}: {e}", flush=True)
                    report_fp.write(f"[case {i}] ERROR: {type(e).__name__}: {e}\n")
                    report_fp.flush()
                    break

            if i < len(cases) - 1:
                time.sleep(10)

        report_fp.write(f"\nFinished at: {time.strftime('%Y-%m-%d %H:%M:%S')}\n")
        report_fp.flush()

    print(f"\n✅ 全部完成，结果已写入: {REPORT_LOG.resolve()}", flush=True)


if __name__ == "__main__":
    main()