"""读 mapping.csv + 后端 chat-logs/{conversationId}.json，构造 LLMTestCase 跑 DeepEval。"""
from __future__ import annotations

import csv
import importlib
import json
import os
from pathlib import Path

from deepeval import evaluate
from deepeval.metrics import (
    AnswerRelevancyMetric,
    TaskCompletionMetric,
    ToolCorrectnessMetric,
)
from deepeval.models import LiteLLMModel
from deepeval.test_case import LLMTestCase, ToolCall
from deepeval.evaluate import AsyncConfig
from dotenv import load_dotenv

import litellm
litellm.suppress_debug_info = True

# 加载上一层的 .env
load_dotenv(Path(__file__).resolve().parent.parent / ".env")

EVAL_DIR = Path(os.getenv("EVAL_LOG_DIR", "./eval-logs"))
BACKEND_CHAT_LOG_DIR = Path(os.getenv("BACKEND_CHAT_LOG_DIR", "../../backend/chat-logs"))
DATASET_MODULE = os.getenv("DATASET", "dataset.dataset_A")
MAPPING_FILE = EVAL_DIR / os.getenv("MAPPING_FILE", "mapping_A.csv")
ZHIPU_API_KEY = os.getenv("ZHIPU_API_KEY", "")

# print(BACKEND_CHAT_LOG_DIR.resolve())


def load_goldens():
    mod = importlib.import_module(DATASET_MODULE)
    return list(mod.dataset.goldens)


def parse_backend_log(conv_id: str) -> dict:
    path = BACKEND_CHAT_LOG_DIR / f"{conv_id}.json"
    # print(path.resolve())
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

    # 空回答或只有半截日志，判定为无效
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

    print(f"Built {len(cases)} test cases (skipped {skipped} invalid/missing logs)")
    if not cases:
        print("没有可用的测试用例，退出。请检查 BACKEND_CHAT_LOG_DIR 和 MAPPING_FILE 路径。")
        return

    judge = build_judge()
    metrics = [
        ToolCorrectnessMetric(threshold=0.8, include_reason=True, model=judge, async_mode=False),
        TaskCompletionMetric(threshold=0.7, include_reason=True, model=judge, async_mode=False),
        AnswerRelevancyMetric(threshold=0.7, include_reason=True, model=judge, async_mode=False),
    ]
    evaluate(
        test_cases=cases,
        metrics=metrics,
        async_config=AsyncConfig(
            run_async=True,       # 保持异步调度框架
            max_concurrent=1,     # 强制同一时刻只跑 1 个
            throttle_value=60,     # 每个用例之间等 3 秒
        ),
    )


if __name__ == "__main__":
    main()