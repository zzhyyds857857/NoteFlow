import re, sys
import os
mode = sys.argv[1]
assert mode in ("none", "redis", "level2"), mode
par = sys.argv[2] if len(sys.argv) > 2 else None   # "true" / "false"
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..', '..'))
for p in [os.path.join(ROOT, "noteflow-note/noteflow-note-biz/src/main/resources/config/application-dev.yml"),
          os.path.join(ROOT, "noteflow-note/noteflow-note-biz/target/classes/config/application-dev.yml")]:
    s = open(p, encoding="utf-8").read()
    s2 = re.sub(r"(cache-mode:[ \t]*)\S+", r"\g<1>" + mode, s)
    if par is not None:
        s2 = re.sub(r"(parallel:[ \t]*)\S+", r"\g<1>" + par, s2)
    assert s2 != s, p
    open(p, "w", encoding="utf-8", newline="\n").write(s2)
print("cache-mode =", mode, "| parallel =", par)
