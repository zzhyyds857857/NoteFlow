"""清空点赞测试状态：删除 Redis 中 bloom / rbitmap / zset 三类 key。

注意：只删这三类前缀，不碰 note:detail:*（缓存实验用）和 SaToken 会话。
"""
import os
import socket

HOST = os.getenv("REDIS_HOST", "127.0.0.1")
PORT = int(os.getenv("REDIS_PORT", "6379"))
PWD = os.getenv("REDIS_PASSWORD", "")


def enc(*args):
    out = b"*%d\r\n" % len(args)
    for a in args:
        b = a.encode() if isinstance(a, str) else a
        out += b"$%d\r\n%s\r\n" % (len(b), b)
    return out


def read(sock):
    buf = b""
    while not buf.endswith(b"\r\n"):
        buf += sock.recv(1)
    t = buf[:1]
    if t in (b"+", b"-"):
        return buf[1:-2].decode()
    if t == b":":
        return int(buf[1:-2])
    if t == b"$":
        n = int(buf[1:-2])
        if n == -1:
            return None
        d = b""
        while len(d) < n + 2:
            d += sock.recv(n + 2 - len(d))
        return d[:n].decode(errors="ignore")
    if t == b"*":
        n = int(buf[1:-2])
        return [read(sock) for _ in range(n)]
    return buf


s = socket.create_connection((HOST, PORT), 5)
if PWD:
    s.sendall(enc("AUTH", PWD))
    read(s)


def cmd(*a):
    s.sendall(enc(*a))
    return read(s)


total = 0
for pat in ("bloom:note:likes:*", "rbitmap:note:likes:*", "user:note:likes:*"):
    _, keys = cmd("SCAN", "0", "MATCH", pat, "COUNT", "10000")[:2]
    while True:
        cursor, keys = cmd("SCAN", "0", "MATCH", pat, "COUNT", "10000")
        if keys:
            total += cmd("DEL", *keys)
        if cursor in ("0", 0):
            break
print("已删除 Redis key:", total)
