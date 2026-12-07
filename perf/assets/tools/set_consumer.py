"""设置点赞消费者参数（同时写本地 yml 与 Nacos，Nacos 优先级更高，必须一起改）。

用法: python set_consumer.py <rate> <mode> <batch> <pull>
     mode: batch | per-message | off
"""
import re
import sys
import urllib.parse
import urllib.request

rate, mode, batch, pull = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4]
LOCAL = ["D:/StudyProject/xiaohashu/xiaohashu/xiaohashu-note/xiaohashu-note-biz/src/main/resources/config/application-dev.yml",
         "D:/StudyProject/xiaohashu/xiaohashu/xiaohashu-note/xiaohashu-note-biz/target/classes/config/application-dev.yml"]

block = (
    "xiaohashu:\n"
    "  note:\n"
    "    consumer:\n"
    f"      rate-limit: {rate}\n"
    f"      rate-limit-mode: {mode}\n"
    f"      batch-size: {batch}\n"
    f"      pull-interval: {pull}\n"
)

# 1) Nacos
data = urllib.parse.urlencode({
    "dataId": "xiaohashu-note-dev.yaml", "group": "DEFAULT_GROUP", "tenant": "xiaohashu",
    "content": block, "type": "yaml"}).encode()
urllib.request.urlopen(urllib.request.Request(
    "http://192.168.100.128:8848/nacos/v1/cs/configs", data=data, method="POST"), timeout=8)

# 2) 本地（保持默认值兜底）
for p in LOCAL:
    s = open(p, encoding="utf-8").read()
    s = re.sub(r"(      rate-limit:[ \t]*)\S+", r"\g<1>" + rate, s)
    s = re.sub(r"(      rate-limit-mode:[ \t]*)\S+", r"\g<1>" + mode, s)
    s = re.sub(r"(      batch-size:[ \t]*)\S+", r"\g<1>" + batch, s)
    s = re.sub(r"(      pull-interval:[ \t]*)\S+", r"\g<1>" + pull, s)
    open(p, "w", encoding="utf-8", newline="\n").write(s)

print(f"Nacos + 本地已更新: rate={rate} mode={mode} batch={batch} pull={pull}")
