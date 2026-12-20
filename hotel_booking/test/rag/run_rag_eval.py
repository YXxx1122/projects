"""读 mapping.csv + 后端 chat-logs，构造带 retrieval_context 的 LLMTestCase，跑 RAG 指标。
串行执行 + 429 自动休息 60s 重试 + 结果落盘日志。
"""
from __future__ import annotations

import csv
import json
import os
import time
from pathlib import Path

import litellm
from deepeval import evaluate
from deepeval.evaluate import AsyncConfig, ErrorConfig
from deepeval.metrics import (
    AnswerRelevancyMetric,
    ContextualPrecisionMetric,
    ContextualRecallMetric,
    ContextualRelevancyMetric,
    FaithfulnessMetric,
    HallucinationMetric,
)
from deepeval.models import LiteLLMModel
from deepeval.test_case import LLMTestCase
from dotenv import load_dotenv

litellm.suppress_debug_info = True
litellm.num_retries = 0
os.environ["OPENAI_MAX_RETRIES"] = "0"
# 把单次尝试超时从默认 88.5s 调大到 300s；设为 None 可完全禁用
os.environ["DEEPEVAL_PER_ATTEMPT_TIMEOUT_SECONDS_OVERRIDE"] = "300"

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
RAG_CSV = Path(os.getenv("RAG_CSV", "./rag.csv"))
MAPPING_FILE = EVAL_DIR / os.getenv("MAPPING_FILE", "mapping_rag.csv")
REPORT_LOG = EVAL_DIR / os.getenv("REPORT_LOG", "rag_eval_report.log")

JUDGE_MODEL = os.getenv("JUDGE_MODEL", "openai/llama-judge")
JUDGE_API_BASE = os.getenv("JUDGE_API_BASE", "http://localhost:8002/v1")

MAX_RETRIES = 5
RETRY_SLEEP_SEC = 60

SEP = "\n\n---\n\n"


def load_rag_rows():
    with RAG_CSV.open(encoding="utf-8") as f:
        return list(csv.DictReader(f))


def split_context(raw: str) -> list[str]:
    """剥掉 Jackson 外层引号，按 buildContextString 的分隔符切分。"""
    if not raw:
        return []
    text = raw.strip()
    if text.startswith('"') and text.endswith('"'):
        try:
            text = json.loads(text)
        except Exception:
            text = text[1:-1]
    text = text.replace("\\n", "\n")
    parts = [p.strip() for p in text.split(SEP) if p.strip()]
    return parts


def parse_backend_log(conv_id: str) -> dict:
    path = BACKEND_CHAT_LOG_DIR / f"{conv_id}.json"
    if not path.exists():
        return {"retrieval_context": [], "final_answer": "", "found": False}

    try:
        raw = json.loads(path.read_text(encoding="utf-8"))
    except Exception:
        return {"retrieval_context": [], "final_answer": "", "found": False}

    retrieval_context = []
    final_answer = ""

    for item in raw:
        if item.get("role") != "assistant":
            continue
        for tr in item.get("tool_results", []) or []:
            if tr.get("name") == "searchHotelKnowledge":
                retrieval_context.extend(split_context(tr.get("data", "")))
        if item.get("content"):
            final_answer = item["content"]

    if not final_answer.strip():
        return {"retrieval_context": retrieval_context, "final_answer": "", "found": False}

    return {
        "retrieval_context": retrieval_context,
        "final_answer": final_answer,
        "found": True,
    }


def build_judge() -> LiteLLMModel:
    return LiteLLMModel(
        model=JUDGE_MODEL,
        api_key="EMPTY",
        api_base=JUDGE_API_BASE,
        temperature=0,
    )


def is_rate_limit_error(exc: Exception) -> bool:
    msg = str(exc).lower()
    return (
        "ratelimit" in msg
        or "429" in msg
        or "速率限制" in msg
        or "访问量过大" in msg
    )


def format_report_block(case_idx: int, tc: LLMTestCase, test_result) -> str:
    lines = []
    lines.append("=" * 80)
    lines.append(f"rag_case_{case_idx}")
    lines.append(f"  Input:           {tc.input}")
    lines.append(f"  Actual Output:   {tc.actual_output}")
    lines.append(f"  Expected Output: {tc.expected_output}")
    ctx_preview = " | ".join(tc.retrieval_context or [])[:300]
    lines.append(f"  Retrieval Ctx:   {ctx_preview}...")
    lines.append("  Metrics:")
    lines.append(f"    {'Status':<8} {'Metric':<24} {'Score':<8} {'Threshold':<10} Reason")
    lines.append("    " + "-" * 74)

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
            reason = f"[{type(err).__name__}] {str(err)[:200]}"
        else:
            status = "PASS" if success else "FAIL"
            score_str = "N/A" if score is None else f"{score:.2f}"
        th_str = "" if threshold is None else f"{threshold}"

        lines.append(f"    {status:<8} {name:<24} {score_str:<8} {th_str:<10} {reason}")
    lines.append("")
    return "\n".join(lines)


def main():
    rows = load_rag_rows()
    if not MAPPING_FILE.exists():
        raise FileNotFoundError(f"找不到映射文件: {MAPPING_FILE.resolve()}")

    cases = []
    skipped = 0
    with MAPPING_FILE.open(encoding="utf-8") as f:
        reader = csv.DictReader(f)
        for row in reader:
            idx = int(row["index"])
            if idx < 20:
                continue
            conv_id = row["conversation_id"]
            if idx >= len(rows):
                continue

            r = rows[idx]
            parsed = parse_backend_log(conv_id)
            if not parsed["found"]:
                print(f"WARN: log not found or empty for conv {conv_id} (index={idx}), skip")
                skipped += 1
                continue

            ctx = parsed["retrieval_context"]
            if not ctx:
                ctx = ["(no relevant context retrieved)"]

            cases.append(LLMTestCase(
                input=r["input"],
                actual_output=parsed["final_answer"],
                expected_output=r["expected_output"],
                retrieval_context=ctx,
                # HallucinationMetric 需要 context 字段
                context=ctx,
            ))

    print(f"Built {len(cases)} RAG test cases (skipped {skipped} invalid/missing logs)", flush=True)
    if not cases:
        print("没有可用的测试用例，退出。请检查 BACKEND_CHAT_LOG_DIR 和 MAPPING_FILE 路径。")
        return

    REPORT_LOG.parent.mkdir(parents=True, exist_ok=True)
    judge = build_judge()

    metrics = [
        ContextualRelevancyMetric(threshold=0.7, include_reason=True, model=judge, async_mode=False),
        ContextualRecallMetric(threshold=0.7, include_reason=True, model=judge, async_mode=False),
        ContextualPrecisionMetric(threshold=0.7, include_reason=True, model=judge, async_mode=False),
        FaithfulnessMetric(threshold=0.7, include_reason=True, model=judge, async_mode=False),
        AnswerRelevancyMetric(threshold=0.7, include_reason=True, model=judge, async_mode=False),
        HallucinationMetric(threshold=0.5, include_reason=True, model=judge, async_mode=False),
    ]

    with REPORT_LOG.open("w", encoding="utf-8") as report_fp:
        header = (
            f"DeepEval RAG Evaluation Report\n"
            f"Generated at: {time.strftime('%Y-%m-%d %H:%M:%S')}\n"
            f"RAG_CSV: {RAG_CSV}\n"
            f"Mapping: {MAPPING_FILE}\n"
            f"Cases: {len(cases)}\n"
        )
        print(header, flush=True)
        report_fp.write(header + "\n")
        report_fp.flush()

        for i, tc in enumerate(cases):
            print(f"\n===== RAG Case {i + 1}/{len(cases)}: {tc.input[:60]} =====", flush=True)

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
                    test_results = getattr(results, "test_results", None) or []
                    if test_results:
                        block = format_report_block(i, tc, test_results[0])
                        print(block, flush=True)
                        report_fp.write(block + "\n")
                        report_fp.flush()

                    has_rate_err = False
                    for tr in test_results:
                        for md in (getattr(tr, "metrics_data", None) or []):
                            err = getattr(md, "error", None)
                            if err and is_rate_limit_error(Exception(str(err))):
                                has_rate_err = True
                    if has_rate_err and attempt < MAX_RETRIES:
                        print(
                            f"[rag case {i}] 检测到限流错误，休息 {RETRY_SLEEP_SEC}s 后重试 "
                            f"(第 {attempt}/{MAX_RETRIES} 次)...",
                            flush=True,
                        )
                        time.sleep(RETRY_SLEEP_SEC)
                        continue

                    print(f"RAG Case {i + 1} done.", flush=True)
                    break
                except Exception as e:
                    if is_rate_limit_error(e) and attempt < MAX_RETRIES:
                        print(
                            f"[rag case {i}] 触发限流 (第 {attempt}/{MAX_RETRIES} 次)，"
                            f"休息 {RETRY_SLEEP_SEC}s 后重试...",
                            flush=True,
                        )
                        time.sleep(RETRY_SLEEP_SEC)
                        continue
                    print(f"RAG Case {i + 1} failed: {type(e).__name__}: {e}", flush=True)
                    report_fp.write(f"[rag case {i}] ERROR: {type(e).__name__}: {e}\n")
                    report_fp.flush()
                    break

            if i < len(cases) - 1:
                time.sleep(10)

        report_fp.write(f"\nFinished at: {time.strftime('%Y-%m-%d %H:%M:%S')}\n")
        report_fp.flush()

    print(f"\n✅ RAG 评测全部完成，结果已写入: {REPORT_LOG.resolve()}", flush=True)


if __name__ == "__main__":
    main()