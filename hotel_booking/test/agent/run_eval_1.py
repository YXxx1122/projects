"""读 mapping.csv + 后端 chat-logs/{conversationId}.json，构造 LLMTestCase 跑 DeepEval。"""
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

# 加载上一层的 .env
load_dotenv(Path(__file__).resolve().parent.parent / ".env")

EVAL_DIR = Path(os.getenv("EVAL_LOG_DIR", "./eval-logs"))
BACKEND_CHAT_LOG_DIR = Path(os.getenv("BACKEND_CHAT_LOG_DIR", "../../backend/chat-logs"))
DATASET_MODULE = os.getenv("DATASET", "dataset.dataset_A")
MAPPING_FILE = EVAL_DIR / os.getenv("MAPPING_FILE", "mapping_A.csv")
ZHIPU_API_KEY = os.getenv("ZHIPU_API_KEY", "")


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
        model="openai/glm-4.7-flash",
        api_key=ZHIPU_API_KEY,
        api_base="https://open.bigmodel.cn/api/paas/v4",
        temperature=0,
    )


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

    judge = build_judge()
    # 注意：ToolCorrectnessMetric 不一定需要 LLM，但保留 model 参数也没问题
    metrics = [
        ToolCorrectnessMetric(threshold=0.8, include_reason=True, model=judge, async_mode=False),
        TaskCompletionMetric(threshold=0.7, include_reason=True, model=judge, async_mode=False),
        AnswerRelevancyMetric(threshold=0.7, include_reason=True, model=judge, async_mode=False),
    ]

    # 👇 关键改动：外层逐条串行，每次只传 1 条 case；单条失败不中断整个脚本
    for i, tc in enumerate(cases):
        print(f"\n===== Case {i + 1}/{len(cases)}: {tc.input[:60]} =====", flush=True)
        try:
            evaluate(
                test_cases=[tc],
                metrics=metrics,
                async_config=AsyncConfig(
                    run_async=True,
                    max_concurrent=1,
                    throttle_value=5,
                ),
                error_config=ErrorConfig(ignore_errors=True),
            )
            print(f"Case {i + 1} done.", flush=True)
        except Exception as e:
            print(f"Case {i + 1} failed: {type(e).__name__}: {e}", flush=True)

        # 每条之间休息 10 秒，避开智谱免费档并发=1 / 高峰 429
        time.sleep(10)


if __name__ == "__main__":
    main()