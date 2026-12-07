import re, sys
"""用法: python switch.py key=value [key=value ...]
支持的 key: cache-mode, parallel, like-check, like-mode, rate, rate-mode, batch
同时改写 src 与 target/classes 两份配置。"""
MAP = {'rate': 'rate-limit', 'rate-mode': 'rate-limit-mode', 'batch': 'batch-size', 'pull': 'pull-interval'}
paths = ["D:/StudyProject/xiaohashu/xiaohashu/xiaohashu-note/xiaohashu-note-biz/src/main/resources/config/application-dev.yml",
         "D:/StudyProject/xiaohashu/xiaohashu/xiaohashu-note/xiaohashu-note-biz/target/classes/config/application-dev.yml"]
for kv in sys.argv[1:]:
    k, v = kv.split('=', 1)
    k = MAP.get(k, k)
    for p in paths:
        s = open(p, encoding='utf-8').read()
        s2 = re.sub(r'(\b%s:[ \t]*)\S+' % re.escape(k), r'\g<1>' + v, s)
        if s2 == s:
            print('未匹配:', k, '->', v, p.split('/')[-4]); continue
        s = s2
        open(p, 'w', encoding='utf-8', newline='\n').write(s)
print('done:', ' '.join(sys.argv[1:]))
