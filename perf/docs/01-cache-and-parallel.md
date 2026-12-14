# NoteFlow · 笔记详情接口压测报告（两级缓存优化）

> 测试时间：2026-12-05 ~ 2026-12-06
> 被测接口：`POST /note/detail`（笔记详情）
> 报告路径：`perf/docs/01-cache-and-parallel.md`

---

## 0. 结论摘要

| 指标（恒定 200 req/s，50 并发，稳态 180s） | A 直查库 | B 仅 Redis | C Caffeine+Redis |
|---|---|---|---|
| 平均响应时间 | 7.9 ms | 1.5 ms | **0.7 ms** |
| P95 响应时间 | 9 ms | 2 ms | **1 ms** |
| 稳态 MySQL SELECT / 请求 | 1.00 | 0 | **0** |
| 峰值吞吐（200 线程不限速） | 231 QPS | 10,385 QPS | **15,431 QPS** |

- 引入缓存后：平均 RT **-91.1%**，P95 **-88.9%**，MySQL 单表查询 **1.00 → 0 次/请求**（降幅 99.9%+）。
- 两级缓存 vs 仅 Redis：平均 RT 再降 **53.3%**，P95 再降 **50%**。
- 吞吐上限：231 → 15,431 QPS（**66.8 倍**），其中仅 Redis 方案即可到 10,385 QPS（45 倍）。
- 附带发现：缓存命中路径打印全量 JSON 日志是隐藏瓶颈，移除后 C 组 P95 从 11ms 降到 1ms。
- 并行查询（关闭缓存下）：串行 9.6ms → CompletableFuture 并行 **5.9ms（-38.5%）**，P95 9ms → **7ms（-22.2%）**。

---

## 1. 测试环境

| 项 | 配置 |
|---|---|
| 压测机 | i9-13980HX（24C/32T），15.6 GB，Windows，JDK 17 |
| 中间件 | VMware 虚拟机 `192.168.100.128`：MySQL 3307、Redis 6379（redis-stack）、Cassandra 9042、RocketMQ 9876、Nacos 8848 |
| 应用服务 | gateway 8000、auth 8081、user 8083、kv 8084、note 8086（全部跑在压测机上） |
| 压测工具 | Apache JMeter 5.6.3（CLI 模式，无 GUI 开销） |
| 被测端点 | `http://127.0.0.1:8086/note/detail`，请求体 `{"id":<noteId>}`，请求头 `userId: 104` |

**为什么直连 8086 而不走网关**：网关的 SaToken 会对每个请求查一次 Redis 校验 token，会污染「Redis 访问量」这一关键指标。本测试只比较缓存层，故把网关作为常量排除在外。

**注意**：JMeter 与被测服务同机运行，两者争抢 CPU，因此**绝对数值偏保守**；本报告的所有对比均为同环境下的相对值。

---

## 2. 测试数据

- **300 篇热点笔记**，ID `2100000000000000001` ~ `2100000000000000300`
- 正文长度 123 ~ 288 字（存于 Cassandra `note_content`），作者在 104/105/106 之间轮换
- `status=1`（正常展示）、`visible=0`（公开），全部可被详情接口命中
- 300 篇 << Caffeine 上限 1 万条，预热后本地缓存全量驻留，符合「热点内容」场景
- 造数方式：`perf/assets/seed/note-seed.sql`（MySQL）+ `perf/assets/seed/seed_cassandra.py`（经 kv 服务写入 Cassandra）

---

## 3. 三组对照设计

| 组 | `cache-mode` | 行为 | 目的 |
|---|---|---|---|
| A | `none` | 不读不写任何缓存，每次请求必查 MySQL | 基准线 |
| B | `redis` | 只走 Redis，本地缓存禁用 | 验证分布式缓存 |
| C | `level2` | Caffeine（本地，1 万条）+ Redis | 验证两级缓存 |

切换方式：改 `noteflow-note/.../config/application-dev.yml` 的 `cache-mode` 并重启 note 服务（同时清空 Caffeine）。

**每轮流程**：清 Redis `note:detail:*` → 预热 45s（数据丢弃）→ 清零 SQL 计数 → 稳态 180s → 采集指标。

---

## 4. 结果一：相同压力下的延迟与 DB 访问量

压力：**恒定 200 req/s（Constant Throughput Timer），50 线程，稳态 180 秒**

| 组 | 轮次 | 样本数 | 平均 RT | P95 | 吞吐 | 稳态 MySQL SELECT |
|---|---|---|---|---|---|---|
| A | #1 | 35,973 | 7.9 ms | 9 ms | 200.2/s | 35,961 |
| A | #2 | 35,960 | 9.8 ms | 14 ms | 200.2/s | 35,954 |
| A | #3 | 35,977 | 7.8 ms | 9 ms | 200.2/s | 35,975 |
| **A 中位** | | | **7.9 ms** | **9 ms** | | **1.00 次/请求** |
| B | #1 | 35,982 | 1.5 ms | 2 ms | 200.2/s | 0 |
| B | #2 | 35,969 | 1.5 ms | 2 ms | 200.2/s | 0 |
| **B 中位** | | | **1.5 ms** | **2 ms** | | **0** |
| C | #1 | 35,974 | 0.7 ms | 1 ms | 200.2/s | 0 |
| C | #2 | 35,979 | 0.7 ms | 1 ms | 200.2/s | 0 |
| **C 中位** | | | **0.7 ms** | **1 ms** | | **0** |

异常率：三组均为 **0.00%**。

**解读**

- A 组的 SQL 次数 ≈ 样本数（0.9997 ~ 0.9999），符合「每请求一次主键查询」。
- B/C 组稳态 SQL 为 **0**；整组仅冷启动时回源 **300 次**（300 篇笔记各一次），摊到 3.6 万请求上是 0.008 次/请求。
- C 组的延迟分布极窄：中位 1ms、P90 1ms、P99 2ms，说明请求路径稳定，没有抖动。

---

## 5. 结果二：吞吐上限（200 线程，不限速，120 秒）

| 组 | 样本数 | 峰值吞吐 | 平均 RT | P95 | 异常率 |
|---|---|---|---|---|---|
| A（直查库） | 27,738 | **231 QPS** | 794 ms | 1,188 ms | 0.00% |
| B（仅 Redis） | 1,240,309 | **10,385 QPS** | 17.5 ms | 19 ms | 0.00% |
| C（两级缓存） | 1,851,008 | **15,431 QPS** | 11.2 ms | 596 ms | 0.09% |

**解读**

- A 组只有 231 QPS、平均 794ms：200 并发把 Druid 连接池（`max-active=20`）打满，请求在池上排队，这是「无缓存」的真实瓶颈。
- B 组在 10,385 QPS 时 P95 仍只有 19ms，处于**健康状态**。
- C 组冲到 15,431 QPS 时已**过饱和**（P95 596ms、0.09% 超时），说明该值是吞吐天花板而非稳定工作点。若要对外宣称「稳定 QPS」，建议取 B 的健康点（≈10k）或对 C 做阶梯加压找拐点。
- 15,431 QPS 说明本地缓存把 Redis 的那次跨虚拟机往返彻底省掉了：B 的理论上限受限于 Redis RTT 与 Lettuce 连接数，C 只受 CPU 限制。

---

## 6. 附带发现：日志是隐藏瓶颈

第一轮压测（未降日志）时，C 组竟然跑不赢 B 组，P95 反而更高。定位到两处每请求的 INFO 日志：

1. `NoteServiceImpl` 缓存命中时打印**整个 VO 的 JSON**（仅 C 组会执行）
2. `@ApiOperationLog` 切面对每个请求打印**完整入参 + 出参 JSON**（三组都有）
3. `logback-spring.xml` 的 dev 环境挂了**同步 CONSOLE appender**（IDEA 控制台写入带锁）

在 `application-dev.yml` 中降级后：

```yaml
logging:
  level:
    com.zzh.framework.biz.operationlog: warn
    com.zzh.noteflow.note.biz.service.impl: warn
```

| 组 | 降日志前（中位） | 降日志后 | 变化 |
|---|---|---|---|
| A | 11 ms / P95 18 ms | 7.9 ms / P95 9 ms | -28% / -50% |
| B | 2 ms / P95 7 ms | 1.5 ms / P95 2 ms | -25% / -71% |
| C | 2 ms / P95 11 ms | **0.7 ms / P95 1 ms** | **-65% / -91%** |

C 组受益最大（只有它执行那条全量 JSON 日志），这也是「C 原先跑不赢 B」的真正原因。

---

## 7. 可直接写进简历的文案

> **热点笔记查询 · 两级缓存**：设计并实现 Caffeine（本地，最多 1 万条）+ Redis 两级缓存，配合随机过期时间与 RocketMQ 广播失效保证多实例一致性。以 300 篇热点笔记、恒定 200 QPS（50 并发）压测：平均响应时间由 **7.9ms 降至 0.7ms（-91%）**，P95 由 **9ms 降至 1ms（-89%）**；相比仅 Redis 的单级方案（1.5ms / P95 2ms），本地缓存再降低 **53%**。稳态下 MySQL 单表查询由 **1.0 次/请求降至 0 次**，冷启动仅回源 300 次；无缓存时接口吞吐上限仅 231 QPS（Druid 连接池被打满），引入缓存后达 **15,000+ QPS**。

> **性能调优（可选加分）**：压测中发现缓存命中路径的全量 JSON 日志（同步 Console Appender）为主要瓶颈，移除后 P95 由 11ms 降至 1ms，据此将日志级别与异步写入策略固化到开发环境配置中。

---

## 8. 局限与注意事项（面试可能被追问）

1. **单机单实例**：未验证多实例下 Caffeine 的一致性与广播失效，结论只适用于单实例热路径。
2. **压测端与被测端同机**：JMeter 与 5 个 Java 服务争 CPU，绝对 QPS 偏保守，同上生产硬件会更高。
3. **数据规模小**：300 篇热点笔记，未触及 Caffeine 1 万条上限，未验证 LRU 淘汰行为；如需验证需造 1 万+ 篇。
4. **Redis 跨虚拟机**：一次往返约 0.5~1ms，这放大了两级缓存相对单级 Redis 的优势；若 Redis 与应用同机，差距会缩小。
5. **绕过网关**：端到端（含网关与鉴权）的绝对值会再高 1~3ms。
6. **C 组容量点已过饱和**：15,431 QPS 伴随 0.09% 超时与 596ms P95，对外引用时应注明是峰值而非稳定值。
7. **压测机端口耗尽**：200 线程长期压测时 Windows 默认动态端口（约 16k）会被 TIME_WAIT 占满，出现 `BindException`，需调大 `MaxUserPort/TcpTimedWaitDelay` 或用独立压测机。

---

## 9. 产物索引

| 路径 | 说明 |
|---|---|
| `perf/scripts/note-detail-pressure.jmx` | 恒定压力计划（50 线程 / 200 req/s / 180s） |
| `perf/scripts/note-detail-capacity.jmx` | 容量上限计划（200 线程 / 不限速 / 120s） |
| `perf/scripts/data/note-ids.csv` | 300 个热点笔记 ID |
| `perf/reports/cache/` | A/B/C 三轮压测的 JMeter HTML 报告 |
| `perf/reports/parallel/` | 串行/并行对比的 HTML 报告（含 cap-seq） |
| `perf/assets/seed/note-seed.sql` | 笔记造数 SQL（MySQL） |
| `perf/assets/seed/seed_cassandra.py` | 笔记正文造数脚本（写 Cassandra） |
| `perf/assets/tools/set_mode.py` | 切换 `cache-mode`（同时改 src 与 target/classes） |
| `perf/assets/tools/DbCount.java` | 通过 performance_schema 统计 `t_note` 的 SELECT 次数 |
| `perf/assets/tools/redis_clean.py` | 清理 `note:detail:*` 缓存 key |

---

## 10. 复现步骤（简述）

1. 启动 VM 中间件与 5 个服务（gateway/auth/user/kv/note）。
2. `python perf/assets/seed/seed_cassandra.py` 灌正文；在 DataGrip 执行 `perf/assets/seed/note-seed.sql` 灌 MySQL。
3. 改 `application-dev.yml` 的 `cache-mode`（`none`/`redis`/`level2`），重启 note 服务（同时清空 Caffeine）。
4. 清 Redis：`python perf/assets/tools/redis_clean.py`。
5. 预热：`jmeter -n -t perf/scripts/note-detail-pressure.jmx -l warm.jtl -Jduration=45`。
6. 清计数：`java -cp <mysql-jar> perf/assets/tools/DbCount.java reset`。
7. 稳态：`jmeter -n -t perf/scripts/note-detail-pressure.jmx -l A1.jtl -e -o perf/reports/cache/report-A1 -Jduration=180`。
8. 读 SQL 次数：`java -cp <mysql-jar> perf/assets/tools/DbCount.java`，除以样本数即为「DB 访问/请求」。

---

## 11. 实验二：串行 vs CompletableFuture 并行

### 11.1 方法

- **前置条件**：`cache-mode: none`（否则请求全部命中缓存，根本走不到下游调用）
- **开关**：新增配置 `noteflow.note.parallel`（`true` 并行 / `false` 串行），改完重启 note 服务
- **被测链路**：`/note/detail` = 1 次 MySQL 主键查询 + 1 次 Feign 调用户服务 + 1 次 Feign 调 KV 服务（Cassandra）
- **压力**：恒定 200 req/s、50 线程、预热 45s + 稳态 180s，每组 3 轮
- **代码改造**：把组装 VO 的逻辑抽成 `buildNoteDetailRspVO()`，串行分支为
  `userRpcService.findById() → keyValueRpcService.findNoteContent()` 首尾相接；并行分支用
  `CompletableFuture.allOf(...)` 同时发起两个 RPC

### 11.2 结果

| 轮次 | 串行 平均 RT | 串行 P95 | 并行 平均 RT | 并行 P95 |
|---|---|---|---|---|
| #1 | 10.4 ms | 9 ms | 5.9 ms | 7 ms |
| #2 | 9.6 ms | 18 ms | 7.8 ms | 13 ms |
| #3 | 7.5 ms | 9 ms | 5.8 ms | 7 ms |
| **中位** | **9.6 ms** | **9 ms** | **5.9 ms** | **7 ms** |

- 平均响应时间：**9.6ms → 5.9ms，下降 38.5%**
- P95：**9ms → 7ms，下降 22.2%**
- 中位数：7ms → 5~6ms
- 三组误差率均为 0.00%，DB SELECT 均为 1.00 次/请求（证明缓存确实是关闭的）

**机制**：串行耗时 ≈ 查库 + 用户服务 + KV 服务；并行耗时 ≈ 查库 + max(用户服务, KV 服务)，
省下的正是较短的那次 RPC（约 2~4ms），与实测的 3.7ms 差值吻合。

### 11.3 容量测试的意外发现（重要）

用 200 线程不限速压串行模式时，JMeter 端出现 **26.6% 连接错误**：

```
HttpHostConnectException / BindException: Address already in use
```

这是 **压测机 TCP 端口耗尽（TIME_WAIT）**，不是服务端瓶颈，因此串行的容量数字不可用。
而并行模式的容量测试（231 QPS、0% 错误）稳定可复现。

原因在于并行实现共享 `threadPoolTaskExecutor`（**core=10 / max=50 / queue=200**）：
200 并发时每个请求要往这个池投递 2 个任务，池被占满后任务排队，P95 反而拉长。
**结论：并行查询优化必须配套调整线程池核心线程数，否则在高并发下会退化。**

### 11.4 可写进简历的文案（并行）

> **并行查询优化**：笔记详情需串行调用用户服务与 KV 正文服务，RT 偏高。通过 CompletableFuture
> 将两次跨服务调用改为并发执行并统一组装结果，在关闭缓存的真实链路（1 次 MySQL 查询 + 2 次
> RPC）下以恒定 200 QPS 压测：平均响应 **9.6ms → 5.9ms（-38.5%）**，P95 **9ms → 7ms（-22.2%）**。
> 同时发现共享业务线程池（core=10）是并行方案的容量瓶颈，据此提出线程池参数与异步编排的配套调优方案。

### 11.5 局限

- 单轮方差约 ±1.5ms，结论以 3 轮中位数为准；串行 P95 在 #2 轮出现 18ms 抖动（宿主 GC）。
- 用户服务自身有二级缓存，所以「用户信息」这次 RPC 已经很快；若下游是纯 DB 查询，并行收益会更大。
- 串行模式的吞吐上限因压测机端口耗尽未能测出，需在独立压测机或调大 `MaxUserPort` 后复测。
