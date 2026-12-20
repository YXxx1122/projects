"""读 rag.csv，逐条调后端 /chat/query，记录 index -> conversationId 的 CSV 映射。"""
from __future__ import annotations

import csv
import os
import time
import uuid
from pathlib import Path

from dotenv import load_dotenv
import requests

load_dotenv(Path(__file__).resolve().parent.parent / ".env")

BASE_URL = os.getenv("HOTEL_API", "http://localhost:9192")
TOKEN = os.getenv("HOTEL_TOKEN", "")
RAG_CSV = Path(os.getenv("RAG_CSV", "./rag.csv"))
OUT_DIR = Path(os.getenv("EVAL_LOG_DIR", "./eval-logs-rag"))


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
    mapping_path = OUT_DIR / "mapping.csv"

    with RAG_CSV.open(encoding="utf-8") as f:
        rows = list(csv.DictReader(f))

    print(f"Loaded {len(rows)} RAG cases from {RAG_CSV}")

    with mapping_path.open("w", newline="", encoding="utf-8") as f:
        writer = csv.writer(f)
        writer.writerow(["index", "input", "conversation_id"])

        for i, row in enumerate(rows, 1):
            question = row["input"]
            conv_id = str(uuid.uuid4())
            print(f"[{i}/{len(rows)}] {question[:70]}")
            try:
                call_agent(question, conv_id)
                writer.writerow([i - 1, question, conv_id])
                f.flush()
            except Exception as e:
                print(f"  FAILED: {e}")
                writer.writerow([i - 1, question, conv_id])
                f.flush()
            time.sleep(0.5)

    print(f"\nMapping written: {mapping_path}")


if __name__ == "__main__":
    main()