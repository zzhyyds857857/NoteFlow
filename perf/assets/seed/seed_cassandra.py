"""把 perf/seed/notes.json 里的笔记正文写入 Cassandra（通过 kv 服务 8084 的接口，无需 cqlsh）。

用法：
    python perf/seed/seed_cassandra.py            # 全量写入
    python perf/seed/seed_cassandra.py 1 50       # 只写前 50 条（调试）

说明：kv 服务的 /kv/note/content/add 是幂等 upsert，重复跑不会产生重复数据。
"""
import json
import os
import sys
import urllib.request
import urllib.error

BASE = os.environ.get("KV_BASE", "http://127.0.0.1:8084")
HERE = os.path.dirname(os.path.abspath(__file__))
NOTES = json.load(open(os.path.join(HERE, "notes.json"), encoding="utf-8"))


def post(uuid: str, content: str) -> bool:
    body = json.dumps({"uuid": uuid, "content": content}, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(
        BASE + "/kv/note/content/add",
        data=body,
        headers={"Content-Type": "application/json; charset=utf-8"},
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=10) as r:
            return b'"success":true' in r.read()
    except Exception:
        return False


def main():
    start, end = 1, len(NOTES)
    if len(sys.argv) >= 3:
        start, end = int(sys.argv[1]), int(sys.argv[2])

    ok = fail = 0
    failed = []
    for i, n in enumerate(NOTES, 1):
        if i < start or i > end:
            continue
        if post(n["uuid"], n["content"]):
            ok += 1
        else:
            fail += 1
            failed.append(n["id"])
        if i % 50 == 0:
            print(f"  已写入 {ok} 条 ...", flush=True)

    print(f"完成：成功 {ok} 条，失败 {fail} 条")
    if failed:
        print("失败清单（前 10 个）：", failed[:10])
        sys.exit(1)


if __name__ == "__main__":
    main()
