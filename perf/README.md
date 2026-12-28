# perf —— 压测证据归档

2026-12-05 ~ 12-06 对NoteFlow做的三组实验的全部证据。**（整理于 2026-12-07）**

## 从哪开始看

| 想了解 | 打开 |
|---|---|
| **所有报告的浏览入口（推荐）** | `reports/index.html` |
| 缓存三组 + 并行查询的结论 | `docs/01-cache-and-parallel.md` |
| 点赞链路（Bloom/Roaring、同步/异步、消费能力、幂等） | `docs/02-like.md` |
| 每一轮的原始指标（可画图） | `docs/results-cache.csv` |
| 想复现 | `scripts/` + `assets/seed/` + `assets/tools/` |

## 目录结构

```
perf/
├── README.md                     ← 本文件（唯一入口）
├── docs/
│   ├── 01-cache-and-parallel.md  缓存三组 + 串行/并行对比
│   ├── 02-like.md                点赞链路四组实验
│   └── results-cache.csv         缓存/并行 17 行明细
├── reports/
│   ├── index.html                25 份报告的索引页（带关键指标）
│   ├── cache/      A1~A3、B1~B2、C1~C2、cap-A/B/C          （10 份）
│   ├── parallel/   seq-1~3、par-1~3、cap-seq                （7 份）
│   └── like/       bloom-sync、bitmap-sync、async、fixed、pull0、multi-1/2/slow（8 份）
├── scripts/
│   ├── note-detail-pressure.jmx  恒定 200 req/s（缓存、并行实验）
│   ├── note-detail-capacity.jmx  200 线程不限速（吞吐上限）
│   ├── note-like.jmx             恒定 320 req/s（点赞）
│   ├── note-like-burst.jmx       8 秒突发（消费能力）
│   └── data/  note-ids.csv、like-pairs.csv
└── assets/
    ├── seed/     造数：note-seed.sql、notes.json、seed_cassandra.py、user-seed.sql…
    ├── tools/    DbStat/Q/DbCount（SQL 与计数）、switch/set_mode/set_consumer（配置切换）、
    │             redis_clean/reset_like_state（清缓存）、stat.py（读报告）、Sender.java（重发消息）
    └── launch/   各服务的启动参数（含本机绝对路径，仅本机可用）
```

## 三组实验的核心数字

**实验一 · 缓存（恒定 200 req/s）**

| | A 直查库 | B 仅 Redis | C 两级缓存 |
|---|---|---|---|
| 平均 RT | 7.9 ms | 1.5 ms | **0.7 ms** |
| P95 | 9 ms | 2 ms | **1 ms** |
| MySQL SELECT/请求 | 1.00 | 0 | **0** |
| 吞吐上限 | 231 /s | 10,385 /s | **15,431 /s** |

**实验二 · 并行查询（关闭缓存，200 req/s）**：平均 9.6 → **5.9 ms**（-38.5%），P95 9 → **7 ms**

**实验三 · 点赞**

| 对比 | 结果 |
|---|---|
| Bloom vs Roaring | 11.7 → 15.0 ms，Roaring 反而更慢（雪花 ID 位偏移导致容器稀疏） |
| 同步 vs 异步 | 11.7 → **6.5 ms**（-44%），P95 20 → **11 ms** |
| 消费能力 | `pull-interval=1000` 时 12.8 条/s，改成 0 后 **320+ 条/s（25 倍）** |
| 死锁 | 修复前 55 次，按 `(user_id, note_id)` 排序后 **0 次** |
| 幂等与顺序 | 重复点赞、重复消费均只落 1 行 ✅；原「奇偶抵消」终态缺陷已改为按 `createTime` 取最新，2026-12-26 正反双组实机复测通过 ✅ |

## 重要提示

1. **测试数据已全部回滚**：300 篇笔记、5000 用户及其点赞记录都已删除，数据库恢复到压测前的 5 篇笔记 / 3 个用户。要复现请先跑 `assets/seed/` 里的脚本，否则 `note-ids.csv` 会全部 404。
2. **`*.jtl` 原始样本与重复生成的 JMeter 前端静态资源已从仓库移除**，保留 `reports/index.html` 与每轮 `statistics.json`（完整样本数、分位数、吞吐与错误率），如需完整交互式图表可用 `scripts/*.jmx` 重新生成。
3. **恒定压力场景的“吞吐”受定时器限速**，不代表接口上限；只有 `cap-*` 和 `report-multi-*` 是不限速的。
4. 两份 `docs/*.md` 里的路径写法是 `perf/...`，若整个 `perf` 目录改名，路径含义不变。
5. `assets/tools/redis_clean.py` 与 `reset_like_state.py` 均通过环境变量 `REDIS_HOST`（默认 `127.0.0.1`）、`REDIS_PORT`（默认 `6379`）、`REDIS_PASSWORD`（默认空）读取连接参数，无明文密码。
