"""发请求，后端按 conversationId 落盘；本脚本记录 golden -> conversationId 的 CSV 映射。"""
from __future__ import annotations

import csv
import os
import time
import uuid
from dotenv import load_dotenv
from pathlib import Path

import requests
import importlib

# 加载上一层的 .env（eval/ 的父目录）
load_dotenv(Path(__file__).resolve().parent.parent / ".env")

BASE_URL = os.getenv("HOTEL_API", "http://localhost:9192")
TOKEN = os.getenv("HOTEL_TOKEN", "")    # 改成自己的token
OUT_DIR = Path(os.getenv("EVAL_LOG_DIR", ""))
DATASET_MODULE = os.getenv("DATASET", "dataset")


def load_goldens():
    mod = importlib.import_module(DATASET_MODULE)
    return list(mod.dataset.goldens)


def call_agent(question: str, conv_id: str) -> dict:
    resp = requests.post(
        f"{BASE_URL}/chat/query",
        headers={"Authorization": f"Bearer {TOKEN}", "Content-Type": "application/json"},
        json={"question": question, "conversationId": conv_id},
        timeout=120,
    )
    resp.raise_for_status()
    return resp.json()


def main():
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    csv_path = OUT_DIR / "mapping.csv"

    goldens = load_goldens()
    with csv_path.open("w", newline="", encoding="utf-8") as f:
        writer = csv.writer(f)
        writer.writerow(["index", "input", "conversation_id"])

        for i, g in enumerate(goldens, 1):
            conv_id = str(uuid.uuid4())
            print(f"[{i}/{len(goldens)}] {g.input[:70]}")
            try:
                call_agent(g.input, conv_id)
                writer.writerow([i - 1, g.input, conv_id])
                f.flush()
            except Exception as e:
                print(f"  FAILED: {e}")
                writer.writerow([i - 1, g.input, conv_id])
                f.flush()
            time.sleep(0.5)

    print(f"\nMapping written: {csv_path}")


if __name__ == "__main__":
    main()