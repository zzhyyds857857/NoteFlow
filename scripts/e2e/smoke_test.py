#!/usr/bin/env python3
"""
NoteFlow 接口端到端冒烟脚本（面向已启动的微服务网关，零第三方依赖，仅使用 Python 3 标准库）。

覆盖核心业务与回归边界：
  1. 验证码发送与登录（经 Redis 读取验证码）
  2. 用户主页查询：DB 回源 userId/age 正确性 + 历史脏缓存自动穿透自愈
  3. 关注列表缓存命中分支返回被关注者 ID + 粉丝列表批量回填 noteTotal/fansTotal
  4. 笔记发布/更新：无 topicId 更新、非法 topicId 拒绝（NOTE-20005）、无正文笔记更新为有正文并持久化 contentUuid
  5. 一级评论分页：旧评论命中本地缓存 + 新发评论立即可见、不污染本地缓存 + pageNo=2 分页切片生效
  6. 作者主页私密笔记：设为仅自己可见后作者主页立即可见、访客公开缓存隔离且不泄露
  7. 可选新用户注册闭环：传入 --register-phone 或 NOTEFLOW_REGISTER_PHONE 时验证 Leaf 发号注册完整链路

用法示例：
  python scripts/e2e/smoke_test.py \
    --gateway http://127.0.0.1:8000 \
    --redis-host 192.168.100.128 \
    --redis-port 6379 \
    --redis-password <PASSWORD> \
    --phone-a <AUTHOR_PHONE> \
    --phone-b <VISITOR_PHONE>
"""

import argparse
import json
import os
import socket
import sys
import time
import urllib.error
import urllib.request
import uuid


class SimpleRedis:
    """最小 RESP 客户端，避免引入第三方 redis-py 依赖。"""

    def __init__(self, host: str, port: int, password: str | None):
        self.sock = socket.create_connection((host, port), timeout=5)
        self.buf = b""
        if password:
            self.cmd("AUTH", password)

    def _read_line(self) -> bytes:
        while b"\r\n" not in self.buf:
            chunk = self.sock.recv(4096)
            if not chunk:
                raise RuntimeError("Redis closed connection")
            self.buf += chunk
        idx = self.buf.index(b"\r\n")
        line = self.buf[:idx]
        self.buf = self.buf[idx + 2 :]
        return line

    def _read_exact(self, n: int) -> bytes:
        while len(self.buf) < n:
            chunk = self.sock.recv(4096)
            if not chunk:
                raise RuntimeError("Redis closed connection")
            self.buf += chunk
        data = self.buf[:n]
        self.buf = self.buf[n:]
        return data

    def _read_resp(self):
        line = self._read_line()
        prefix = line[:1]
        payload = line[1:]
        if prefix == b"+":
            return payload.decode("utf-8")
        if prefix == b"-":
            raise RuntimeError(f"Redis error: {payload.decode('utf-8', errors='replace')}")
        if prefix == b":":
            return int(payload)
        if prefix == b"$":
            length = int(payload)
            if length == -1:
                return None
            data = self._read_exact(length)
            self._read_exact(2)
            return data.decode("utf-8")
        if prefix == b"*":
            count = int(payload)
            if count == -1:
                return None
            return [self._read_resp() for _ in range(count)]
        raise RuntimeError(f"Unknown RESP prefix: {line!r}")

    def cmd(self, *args):
        parts = [f"*{len(args)}\r\n".encode("utf-8")]
        for arg in args:
            raw = str(arg).encode("utf-8")
            parts.append(f"${len(raw)}\r\n".encode("utf-8"))
            parts.append(raw + b"\r\n")
        self.sock.sendall(b"".join(parts))
        return self._read_resp()

    def close(self):
        try:
            self.sock.close()
        except Exception:
            pass


def post_json(gateway: str, path: str, body: dict, token: str | None = None):
    data = json.dumps(body).encode("utf-8")
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    req = urllib.request.Request(gateway.rstrip("/") + path, data=data, headers=headers, method="POST")
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            return resp.status, json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", errors="replace")
        try:
            return e.code, json.loads(raw)
        except Exception:
            return e.code, {"raw": raw}


def post_multipart(gateway: str, path: str, fields: dict, token: str | None = None):
    boundary = "----NoteFlowSmoke" + uuid.uuid4().hex
    chunks = []
    for k, v in fields.items():
        chunks.append(f"--{boundary}\r\n".encode("utf-8"))
        chunks.append(f'Content-Disposition: form-data; name="{k}"\r\n\r\n'.encode("utf-8"))
        chunks.append(f"{v}\r\n".encode("utf-8"))
    chunks.append(f"--{boundary}--\r\n".encode("utf-8"))
    headers = {"Content-Type": f"multipart/form-data; boundary={boundary}"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    req = urllib.request.Request(
        gateway.rstrip("/") + path, data=b"".join(chunks), headers=headers, method="POST"
    )
    with urllib.request.urlopen(req, timeout=15) as resp:
        return resp.status, json.loads(resp.read().decode("utf-8"))


def assert_true(cond: bool, msg: str):
    if not cond:
        raise AssertionError(msg)


def login_via_otp(gateway: str, rds: SimpleRedis, phone: str) -> str:
    for attempt in range(20):
        rds.cmd("DEL", f"verification_code:{phone}")
        status, res = post_json(gateway, "/auth/verification/code/send", {"phone": phone})
        if status == 200 and isinstance(res, dict) and res.get("success"):
            break
        if attempt == 19:
            raise AssertionError(f"send OTP failed for {phone}: {status} {res}")
        time.sleep(1)

    code_raw = rds.cmd("GET", f"verification_code:{phone}")
    assert_true(code_raw is not None, f"OTP not found in Redis for {phone}")
    otp_code = code_raw.strip('"')
    status, res = post_json(gateway, "/auth/login", {"phone": phone, "code": otp_code, "type": 1})
    assert_true(
        status == 200 and res.get("success") and res.get("data"),
        f"login/register failed for {phone}: {status} {res}",
    )
    return res["data"]


def parse_args():
    parser = argparse.ArgumentParser(description="NoteFlow E2E API Smoke Test")
    parser.add_argument("--gateway", default=os.getenv("NOTEFLOW_GATEWAY_URL", "http://127.0.0.1:8000"))
    parser.add_argument("--redis-host", default=os.getenv("NOTEFLOW_REDIS_HOST", "127.0.0.1"))
    parser.add_argument("--redis-port", type=int, default=int(os.getenv("NOTEFLOW_REDIS_PORT", "6379")))
    parser.add_argument("--redis-password", default=os.getenv("NOTEFLOW_REDIS_PASSWORD", ""))
    parser.add_argument("--phone-a", default=os.getenv("NOTEFLOW_TEST_PHONE_A", ""), help="作者账号手机号")
    parser.add_argument("--phone-b", default=os.getenv("NOTEFLOW_TEST_PHONE_B", ""), help="访客/互动账号手机号")
    parser.add_argument(
        "--register-phone",
        default=os.getenv("NOTEFLOW_REGISTER_PHONE", ""),
        help="可选：用于验证新用户注册（Leaf 发号）闭环的手机号",
    )
    return parser.parse_args()


def main():
    args = parse_args()
    if not args.phone_a or not args.phone_b:
        print(
            "ERROR: 请通过 --phone-a/--phone-b 或环境变量 NOTEFLOW_TEST_PHONE_A / NOTEFLOW_TEST_PHONE_B 指定测试手机号。",
            file=sys.stderr,
        )
        sys.exit(2)
    if args.phone_a == args.phone_b:
        print("ERROR: phone-a 与 phone-b 必须为两个不同账号。", file=sys.stderr)
        sys.exit(2)

    rds = SimpleRedis(args.redis_host, args.redis_port, args.redis_password or None)
    token_a = None
    token_b = None
    token_reg = None
    user_a = None
    user_b = None
    created_note_ids = []
    created_comment_ids = []
    followed_in_test = False

    try:
        print(f"[0] Logging in Author & Visitor via {args.gateway}...")
        token_a = login_via_otp(args.gateway, rds, args.phone_a)
        token_b = login_via_otp(args.gateway, rds, args.phone_b)

        for _ in range(15):
            st_b, res_b = post_json(args.gateway, "/user/user/profile", {}, token=token_b)
            if st_b == 200 and isinstance(res_b, dict) and res_b.get("success"):
                user_b = res_b["data"].get("userId")
                break
            time.sleep(1)
        assert_true(user_b is not None and int(user_b) > 0, f"Resolve visitor userId failed: {res_b}")

        # ------------------------------------------------------------------
        # Case 1: 用户主页 DB 回源 userId/age 与历史脏缓存穿透自愈
        # ------------------------------------------------------------------
        print("[1] Verifying user profile DB fallback & dirty cache self-healing...")
        st, res = post_json(args.gateway, "/user/user/profile", {}, token=token_a)
        assert_true(st == 200 and res.get("success"), f"initial profile failed: {st} {res}")
        user_a = res["data"].get("userId")
        assert_true(user_a is not None and int(user_a) > 0, f"Case 1 FAILED: invalid userId {res}")

        st, res = post_multipart(
            args.gateway,
            "/user/user/update",
            {"userId": str(user_a), "birthday": "1998-06-15"},
            token=token_a,
        )
        assert_true(st == 200 and res.get("success"), f"update birthday failed: {st} {res}")
        time.sleep(1.5)
        profile_key = f"user:profile:{user_a}"
        rds.cmd("DEL", profile_key)

        st, res = post_json(args.gateway, "/user/user/profile", {"userId": user_a}, token=token_a)
        assert_true(st == 200 and res.get("success"), f"profile DB fallback failed: {st} {res}")
        p_db = res["data"]
        assert_true(p_db.get("userId") == user_a and p_db.get("age", 0) >= 25, f"Case 1 FAILED: {p_db}")

        dirty_inner = json.dumps({"nickname": "legacy-dirty", "age": 0})
        rds.cmd("SET", profile_key, json.dumps(dirty_inner), "EX", 300)
        st, res = post_json(args.gateway, "/user/user/profile", {"userId": user_a}, token=token_a)
        assert_true(st == 200 and res.get("success"), f"dirty cache heal failed: {st} {res}")
        p_heal = res["data"]
        assert_true(p_heal.get("userId") == user_a and p_heal.get("age", 0) >= 25, f"Case 1 FAILED heal: {p_heal}")
        print(f"    PASS Case 1: userId={user_a}, age={p_heal['age']}")

        # ------------------------------------------------------------------
        # Case 2: 关注列表缓存命中 userId + 粉丝列表批量回填计数
        # ------------------------------------------------------------------
        print("[2] Verifying following list cache-hit userId & fans list count hydration...")
        st, res = post_json(args.gateway, "/relation/relation/follow", {"followUserId": user_b}, token=token_a)
        if st == 200 and res.get("success"):
            followed_in_test = True
            time.sleep(1.5)
        elif res.get("errorCode") != "RELATION-20004":
            raise AssertionError(f"follow failed: {st} {res}")

        post_json(args.gateway, "/relation/relation/following/list", {"userId": user_a, "pageNo": 1}, token=token_a)
        time.sleep(0.5)
        st, res = post_json(
            args.gateway, "/relation/relation/following/list", {"userId": user_a, "pageNo": 1}, token=token_a
        )
        assert_true(st == 200 and res.get("success"), f"following list failed: {st} {res}")
        following_ids = [item.get("userId") for item in (res.get("data") or [])]
        assert_true(user_b in following_ids and user_a not in following_ids, f"Case 2 FAILED following: {following_ids}")

        st, fans_res = post_json(
            args.gateway, "/relation/relation/fans/list", {"userId": user_b, "pageNo": 1}, token=token_b
        )
        assert_true(st == 200 and fans_res.get("success"), f"fans list failed: {st} {fans_res}")
        fans_items = fans_res.get("data") or []
        fan_a = [item for item in fans_items if item.get("userId") == user_a]
        assert_true(
            len(fan_a) >= 1 and fan_a[0].get("noteTotal") is not None and fan_a[0].get("fansTotal") is not None,
            f"Case 2 FAILED fans counts: {fans_items}",
        )
        print(
            f"    PASS Case 2: followingIds={following_ids}, fan({user_a}) noteTotal={fan_a[0]['noteTotal']} fansTotal={fan_a[0]['fansTotal']}"
        )

        # ------------------------------------------------------------------
        # Case 3: 笔记更新（无 topicId / 非法 topicId / 无正文改有正文持久化 contentUuid）
        # ------------------------------------------------------------------
        print("[3] Verifying note update (no topicId, invalid topicId, empty->non-empty contentUuid)...")
        marker = f"SMOKE_NOTE_{int(time.time())}"
        # 先发布一篇“无正文”图文笔记
        st, res = post_json(
            args.gateway,
            "/note/note/publish",
            {
                "type": 0,
                "imgUris": ["https://cdn.example.com/smoke-cover.png"],
                "title": f"{marker}_EMPTY_ORIG",
            },
            token=token_a,
        )
        assert_true(st == 200 and res.get("success"), f"publish empty-content note failed: {st} {res}")
        time.sleep(1.0)

        st, res = post_json(args.gateway, "/note/note/published/list", {"userId": user_a}, token=token_a)
        assert_true(st == 200 and res.get("success"), f"published list failed: {st} {res}")
        matched = [n for n in ((res.get("data") or {}).get("notes") or []) if n.get("title") == f"{marker}_EMPTY_ORIG"]
        assert_true(len(matched) >= 1, f"Newly published note not found: {res}")
        note_id = matched[0]["noteId"]
        created_note_ids.append(note_id)

        # 3A: 无正文 -> 仍无正文（验证不再对 null contentUuid 调 deleteNoteContent 触发 NPE）
        st, res = post_json(
            args.gateway,
            "/note/note/update",
            {
                "id": note_id,
                "type": 0,
                "imgUris": ["https://cdn.example.com/smoke-cover-2.png"],
                "title": f"{marker}_STILL_EMPTY",
            },
            token=token_a,
        )
        assert_true(st == 200 and res.get("success"), f"Case 3A FAILED empty->empty update: {st} {res}")

        # 3B: 无正文 -> 有正文且不传 topicId（验证无 topicId 放行 + 新 contentUuid 回写 t_note）
        st, res = post_json(
            args.gateway,
            "/note/note/update",
            {
                "id": note_id,
                "type": 0,
                "imgUris": ["https://cdn.example.com/smoke-cover-3.png"],
                "title": f"{marker}_WITH_BODY",
                "content": f"{marker}_NEW_CONTENT_BODY",
            },
            token=token_a,
        )
        assert_true(st == 200 and res.get("success"), f"Case 3B FAILED empty->content update: {st} {res}")

        st, res = post_json(args.gateway, "/note/note/detail", {"id": note_id}, token=token_a)
        assert_true(st == 200 and res.get("success"), f"note detail failed: {st} {res}")
        detail = res["data"]
        assert_true(
            detail.get("title") == f"{marker}_WITH_BODY" and detail.get("content") == f"{marker}_NEW_CONTENT_BODY",
            f"Case 3B FAILED detail content not persisted: {detail}",
        )

        # 3C: 非法 topicId 仍必须抛 NOTE-20005
        st, res = post_json(
            args.gateway,
            "/note/note/update",
            {
                "id": note_id,
                "type": 0,
                "imgUris": ["https://cdn.example.com/smoke-cover-3.png"],
                "title": f"{marker}_BAD_TOPIC",
                "content": f"{marker}_NEW_CONTENT_BODY",
                "topicId": 99999999,
            },
            token=token_a,
        )
        assert_true(not res.get("success") and res.get("errorCode") == "NOTE-20005", f"Case 3C FAILED: {st} {res}")
        print(f"    PASS Case 3: noteId={note_id} (empty->empty, empty->body+noTopic, invalidTopic=NOTE-20005)")

        # ------------------------------------------------------------------
        # Case 4: 一级评论新发布立即可见 + 不污染本地缓存 + 分页切片
        # ------------------------------------------------------------------
        print("[4] Verifying top-level comment immediate visibility & pagination slice...")
        c_prefix = f"SMOKE_CMT_{int(time.time())}"
        for idx in (1, 2):
            st, res = post_json(
                args.gateway, "/comment/comment/publish", {"noteId": note_id, "content": f"{c_prefix}_{idx}"}, token=token_a
            )
            assert_true(st == 200 and res.get("success"), f"publish comment #{idx} failed: {st} {res}")

        pre = []
        for _ in range(10):
            time.sleep(1.0)
            st, res = post_json(args.gateway, "/comment/comment/list", {"noteId": note_id, "pageNo": 1}, token=token_a)
            if st == 200 and res.get("success") and len(res.get("data") or []) == 2:
                pre = res["data"]
                break
        assert_true(len(pre) == 2, f"Precondition failed: expected 2 comments, got {res}")
        time.sleep(1.0)
        post_json(args.gateway, "/comment/comment/list", {"noteId": note_id, "pageNo": 1}, token=token_a)

        st, res = post_json(
            args.gateway, "/comment/comment/publish", {"noteId": note_id, "content": f"{c_prefix}_3_NEW"}, token=token_a
        )
        assert_true(st == 200 and res.get("success"), f"publish comment #3 failed: {st} {res}")

        first = None
        for _ in range(10):
            time.sleep(1.0)
            st, res = post_json(args.gateway, "/comment/comment/list", {"noteId": note_id, "pageNo": 1}, token=token_a)
            if st == 200 and res.get("success") and res.get("totalCount", 0) >= 3:
                first = res
                break
        assert_true(first is not None, f"Comment #3 totalCount did not arrive: {res}")
        first_ids = [c["commentId"] for c in (first.get("data") or [])]
        first_contents = [c.get("content") for c in (first.get("data") or [])]
        assert_true(
            len(first_ids) == 3 and len(set(first_ids)) == 3 and f"{c_prefix}_3_NEW" in first_contents,
            f"Case 4 FAILED 1st refresh: ids={first_ids} contents={first_contents}",
        )

        time.sleep(0.5)
        st, second = post_json(args.gateway, "/comment/comment/list", {"noteId": note_id, "pageNo": 1}, token=token_a)
        second_ids = [c["commentId"] for c in (second.get("data") or [])]
        second_contents = [c.get("content") for c in (second.get("data") or [])]
        assert_true(
            len(second_ids) == 3 and len(set(second_ids)) == 3 and f"{c_prefix}_3_NEW" in second_contents,
            f"Case 4 FAILED 2nd refresh: ids={second_ids} contents={second_contents}",
        )
        created_comment_ids.extend(second_ids)

        st, page2 = post_json(args.gateway, "/comment/comment/list", {"noteId": note_id, "pageNo": 2}, token=token_a)
        assert_true(st == 200 and page2.get("success") and len(page2.get("data") or []) == 0, f"Case 4 FAILED page2: {page2}")
        print(f"    PASS Case 4: 3 distinct comments visible on 1st & 2nd refresh, pageNo=2 -> 0 items")

        # ------------------------------------------------------------------
        # Case 5: 作者私密笔记可见 + 访客公开缓存隔离
        # ------------------------------------------------------------------
        print("[5] Verifying private note visibility & public cache isolation...")
        st, vis_before = post_json(args.gateway, "/note/note/published/list", {"userId": user_a}, token=token_b)
        vis_before_ids = [n["noteId"] for n in ((vis_before.get("data") or {}).get("notes") or [])]
        assert_true(note_id in vis_before_ids, f"Precondition failed: public note missing for visitor")

        st, res = post_json(args.gateway, "/note/note/visible/onlyme", {"id": note_id}, token=token_a)
        assert_true(st == 200 and res.get("success"), f"visibleOnlyMe failed: {st} {res}")
        time.sleep(0.5)

        st, author_list = post_json(args.gateway, "/note/note/published/list", {"userId": user_a}, token=token_a)
        author_ids = [n["noteId"] for n in ((author_list.get("data") or {}).get("notes") or [])]
        assert_true(note_id in author_ids, f"Case 5 FAILED: private note missing for author")

        st, vis_after = post_json(args.gateway, "/note/note/published/list", {"userId": user_a}, token=token_b)
        vis_after_ids = [n["noteId"] for n in ((vis_after.get("data") or {}).get("notes") or [])]
        assert_true(note_id not in vis_after_ids, f"Case 5 FAILED: private note leaked to visitor")

        post_json(args.gateway, "/note/note/published/list", {"userId": user_a}, token=token_a)
        st, vis_again = post_json(args.gateway, "/note/note/published/list", {"userId": user_a}, token=token_b)
        vis_again_ids = [n["noteId"] for n in ((vis_again.get("data") or {}).get("notes") or [])]
        assert_true(note_id not in vis_again_ids, f"Case 5 FAILED: private note leaked after author query")
        print(f"    PASS Case 5: private noteId={note_id} visible to author, isolated from visitor")

        # ------------------------------------------------------------------
        # Case 6 (可选): 新用户注册闭环（Leaf leaf-segment-noteflow-id 发号验证）
        # ------------------------------------------------------------------
        if args.register_phone:
            print(f"[6] Verifying new user registration flow (phone={args.register_phone})...")
            token_reg = login_via_otp(args.gateway, rds, args.register_phone)
            st, reg_profile = post_json(args.gateway, "/user/user/profile", {}, token=token_reg)
            assert_true(
                st == 200 and reg_profile.get("success") and reg_profile["data"].get("userId"),
                f"Case 6 FAILED new user profile: {st} {reg_profile}",
            )
            reg_data = reg_profile["data"]
            assert_true(
                bool(reg_data.get("noteflowId")),
                f"Case 6 FAILED missing generated noteflowId: {reg_data}",
            )
            print(
                f"    PASS Case 6: registered/logged-in userId={reg_data['userId']}, noteflowId={reg_data['noteflowId']}"
            )

        print("\nALL SMOKE TEST CASES PASSED!")
    finally:
        print("\n[Cleanup] Removing temporary smoke test records...")
        if token_a:
            for cid in created_comment_ids:
                try:
                    post_json(args.gateway, "/comment/comment/delete", {"commentId": cid}, token=token_a)
                except Exception:
                    pass
            for nid in created_note_ids:
                try:
                    post_json(args.gateway, "/note/note/delete", {"id": nid}, token=token_a)
                except Exception:
                    pass
            if followed_in_test and user_b is not None:
                try:
                    post_json(args.gateway, "/relation/relation/unfollow", {"unfollowUserId": user_b}, token=token_a)
                except Exception:
                    pass
            try:
                post_json(args.gateway, "/auth/logout", {}, token=token_a)
            except Exception:
                pass
        if token_b:
            try:
                post_json(args.gateway, "/auth/logout", {}, token=token_b)
            except Exception:
                pass
        if token_reg:
            try:
                post_json(args.gateway, "/auth/logout", {}, token=token_reg)
            except Exception:
                pass
        rds.close()
        print("[Cleanup] Done.")


if __name__ == "__main__":
    main()
