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
    if t in (b"+", b"-", b":"):
        return int(buf[1:-2]) if t == b":" else buf[1:-2].decode(errors="ignore")
    if t == b"$":
        n = int(buf[1:-2])
        if n == -1: return None
        d = b""
        while len(d) < n + 2: d += sock.recv(n + 2 - len(d))
        return d[:n].decode(errors="ignore")
    if t == b"*":
        n = int(buf[1:-2]); return [read(sock) for _ in range(n)]
    return buf

s = socket.create_connection((HOST, PORT), 5)
if PWD:
    s.sendall(enc("AUTH", PWD)); read(s)
s.sendall(enc("SCAN", "0", "MATCH", "note:detail:*", "COUNT", "1000")); r = read(s)
keys, cursor = r[1], r[0]
if keys:
    s.sendall(enc("DEL", *keys)); deleted = read(s)
else:
    deleted = 0
print(f"已删除 {deleted} 个 note:detail:* key（剩余 cursor={cursor}）")
