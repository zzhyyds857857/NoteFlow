import json,sys
d=json.load(open(sys.argv[1]+'/statistics.json',encoding='utf-8'))['Total']
print('%s: 样本=%d 平均=%.1fms 中位=%d P90=%d P95=%d P99=%d 吞吐=%.1f/s 异常=%.2f%%'%(
 sys.argv[1],d['sampleCount'],d['meanResTime'],d['medianResTime'],d['pct1ResTime'],d['pct2ResTime'],d['pct3ResTime'],d['throughput'],d['errorPct']))
