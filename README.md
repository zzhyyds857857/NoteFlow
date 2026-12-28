<div align="center">

<img src="docs/images/logo.svg" alt="NoteFlow logo" width="88" height="88">

# NoteFlow

**面向创作者与社区用户的分布式内容分享微服务平台**  
两级缓存与并行聚合 · 顺序消息削峰防死锁 · 零信任网关边界 · 全链路可观测 · 25 轮压测实证

[架构决策 ADR](docs/ARCHITECTURE_DECISIONS.md) · [压测证据](perf/README.md) · [前端与实测](noteflow-web/README.md) · [接口冒烟](scripts/e2e/README.md)

<p>
  <img alt="Java 17" src="https://img.shields.io/badge/Java-17-2C2623?style=flat-square&logo=openjdk&logoColor=white">
  <img alt="Spring Boot 3" src="https://img.shields.io/badge/Spring_Boot-3.0-6DB33F?style=flat-square&logo=springboot&logoColor=white">
  <img alt="Spring Cloud Alibaba" src="https://img.shields.io/badge/Spring_Cloud_Alibaba-Nacos_%7C_Sentinel_%7C_Gateway-FF6A00?style=flat-square">
  <img alt="MySQL 8" src="https://img.shields.io/badge/MySQL-8.0-4479A1?style=flat-square&logo=mysql&logoColor=white">
  <img alt="Redis" src="https://img.shields.io/badge/Redis-Caffeine_%2B_Bloom_%2B_Lua-DC382D?style=flat-square&logo=redis&logoColor=white">
  <img alt="RocketMQ" src="https://img.shields.io/badge/RocketMQ-Orderly_%2B_Tx-D77310?style=flat-square">
  <br>
  <img alt="Cassandra & ES" src="https://img.shields.io/badge/Storage-Cassandra_%2B_Elasticsearch_%2B_Canal-1287B1?style=flat-square">
  <img alt="Vue 3" src="https://img.shields.io/badge/Vue_3-TS_%2B_Tailwind_v4-4FC08D?style=flat-square&logo=vuedotjs&logoColor=white">
  <a href="https://github.com/zzhyyds857857/NoteFlow/actions/workflows/ci.yml"><img alt="NoteFlow CI" src="https://github.com/zzhyyds857857/NoteFlow/actions/workflows/ci.yml/badge.svg"></a>
  <img alt="Unit Tests" src="https://img.shields.io/badge/Unit_Tests-113_Java_%2B_11_Web-2ea44f?style=flat-square">
  <img alt="JMeter Benchmarks" src="https://img.shields.io/badge/JMeter_Runs-25_Verified-22c55e?style=flat-square">
  <img alt="License" src="https://img.shields.io/badge/License-MIT-2C2623?style=flat-square">
</p>

[概览](#概览) ·
[界面实机预览](#界面实机预览) ·
[核心亮点](#核心亮点) ·
[压测与证伪结果](#压测与证伪结果) ·
[系统架构](#系统架构) ·
[快速启动](#快速启动) ·
[测试与回归](#测试与回归) ·
[项目结构](#项目结构) ·
[范围与限制](#范围与限制)

<br>

<img src="docs/images/discover.png" alt="NoteFlow 发现流与多维筛选实机截图" width="100%">

<sub>联机真机实拍（<code>1440×900</code> 2x Retina）· 奶油黑咖（Warm Neutrals / Espresso）设计语言 · 经 <code>noteflow-gateway:8000</code> 对接全量后端微服务与 MinIO / Elasticsearch / Cassandra：支持无关键词发现流、图文/视频筛选与排序、ES 安全分词高亮及瀑布流卡片交互。</sub>

<br><br>

<table>
  <tr>
    <td align="center" width="25%"><strong>0.7 ms（-91%）</strong><br><sub>200 QPS 恒压详情平均 RT<br>稳态 DB 查询 1.0 → 0</sub></td>
    <td align="center" width="25%"><strong>15,431 req/s</strong><br><sub>Caffeine L1 + Redis L2<br>200 线程吞吐上限（66×）</sub></td>
    <td align="center" width="25%"><strong>55 → 0 次死锁</strong><br><sub>唯一键升序批量 upsert<br>消费吞吐 25× · 终态 100% 一致</sub></td>
    <td align="center" width="25%"><strong>40 + 3 零依赖测试</strong><br><sub>113 后端 + 11 前端用例<br>36 模块全量 CI 绿标</sub></td>
  </tr>
</table>

</div>

---

## 概览

NoteFlow 是一个围绕 **UGC 内容社区真实读写矛盾** 演进的分布式微服务平台，覆盖图文/视频笔记发布、热点详情查询、高频点赞收藏、二级评论热度与关注关系。项目拒绝为堆砌中间件而做过度设计，所有核心方案均由业务痛点反推，并围绕生产四要素——**Eval（对照压测与回归）· Trace（链路与指标）· Security（零信任与限流）· Deploy（配置隔离与优雅停机）** 完成工程闭环。

| 业务域 | 核心能力与关键约束 |
| --- | --- |
| **内容发布与检索** | 图文（1–8 张）/ 视频 MinIO 上传 · MySQL 元数据 + Cassandra 正文跨库事务发布 · ES 全文检索与 Canal 增量同步 · 公开/仅自己可见双向切换 |
| **热点阅读与互动** | Caffeine L1 + Redis L2 热点笔记详情缓存 · 点赞 / 收藏高并发异步削峰 · 个人主页「笔记 / 收藏 / 赞过」三 Tab 游标分页 |
| **二级评论与热度** | 一级/二级评论分页与热度排序 · 评论点赞批量顺序落库 · MQ 发送失败表重试与死信熔断 |
| **用户、关系与计数** | 验证码/密码认证（Sa-Token + Leaf 号段发号）· 关注/取关顺序落库 · `BufferTrigger` 聚合计数 + T+1 分片对账 |

典型业务闭环如何驱动技术选型：
1. **极端读多写少 + 详情多源聚合 + 私密边界**：热点笔记走 Caffeine L1 + Redis L2 + 进程内 SingleFlight + 分布式互斥锁防击穿；回源通过独立 IO 线程池 `noteDetailExecutor` 并行聚合用户资料与 Cassandra 正文；私密笔记采用缓存后置可见性校验与作者直查 DB 策略，杜绝公开缓存串权。
2. **高频点赞突发 + 19 位雪花 ID + 终态一致性**：读判重采用 Redis Bloom + ZSet（同硬件压测证伪 64 位 Roaring Bitmap 在雪花 ID 稀疏分布下反而变慢 +28%、内存增至 3.3×）；写路径经按 `userId` 分区的 RocketMQ 顺序消息削峰，消费端按 `createTime` 保留终态并按唯一键升序批量 upsert 消除死锁。
3. **计数热点行锁 + 弱依赖降级 + 优雅停机**：全仓 8 个计数/热度聚合消费者采用 `BufferTrigger`（1000 条或 1 秒）攒批刷写，结合全仓 12 服务 `server.shutdown: graceful` + `@PreDestroy` 刷盘 + XXL-JOB T+1 分片对账形成双保险；计数服务作为弱依赖配置 `CountFeignApiFallback` 降级兜底。

> [!NOTE]
> **工程实践与沙箱声明。** 本项目面向 Java 后端架构演进、高并发读写治理与本地全栈演示，所有演示数据均为合成与实拍素材，不接入真实短信通道或公网生产流量。

---

## 界面实机预览

配套 Web 客户端 `noteflow-web`（Vue 3 + TypeScript + Vite 6 + Tailwind CSS v4），以下界面均采集自 `1440×900` 真机联调环境（详见 [noteflow-web/README.md](noteflow-web/README.md)）：

<table>
  <tr>
    <td width="50%" align="center" valign="top">
      <img src="docs/images/note-detail.png" alt="双栏笔记详情弹窗" width="100%">
      <br>
      <sub><b>双栏笔记详情与二级评论</b><br>多图轮播 / 视频播放 · 乐观更新点赞收藏 · 作者置顶与私密双向切换 · 二级评论展开回复</sub>
    </td>
    <td width="50%" align="center" valign="top">
      <img src="docs/images/profile-tabs.png" alt="个人主页三 Tab 游标分页" width="100%">
      <br>
      <sub><b>个人主页三 Tab（笔记 / 收藏 / 赞过）</b><br>基于 <code>(user_id, status, id)</code> 联合索引游标分页 · 取消互动实时同步 · 私密笔记他人不可见</sub>
    </td>
  </tr>
</table>

---

## 核心亮点

### 1. 高并发读治理与缓存隔离
- **两级缓存与防穿透/击穿/雪崩**：`NoteDetailCacheManager` 统一管理 Caffeine L1 + Redis L2，结合随机 TTL、短 TTL 空值占位、进程内 SingleFlight + 跨实例 Redis 互斥锁（Double-Check + Lua 令牌校验安全释放）以及 RocketMQ 广播模式失效多实例本地缓存。
- **详情并行聚合与线程池隔离**：拆出独立 IO 密集型 `noteDetailExecutor`（`core=32, max=64`）并行拉取用户资料与 Cassandra 正文，与旁路异步 `taskExecutor` 隔离，消除压测定位到的共享池排队瓶颈。

### 2. 高频写削峰、方案证伪与最终一致
- **数据结构证伪与顺序削峰**：用实测数据否决直觉上的 64 位 Roaring Bitmap，保留 Redis Bloom + ZSet 三层查重体系；写路径经按 `userId` 分区的顺序消息削峰，支持 Nacos 动态热更新消费令牌桶阈值。
- **死锁消除与终态合并**：点赞与评论点赞消费端均按 `createTime` 保留同用户最新终态（修复“奇偶抵消”跨批次终态反转缺陷），并在批量写库前按联合唯一索引 `(user_id, note_id)` / `(user_id, comment_id)` 升序固定加锁顺序，消除并发死锁。
- **评论可靠投递与死信熔断**：异步发 MQ 失败先走 Spring Retry，仍失败落库 `t_mq_send_fail`；`MqRetryJob` 通过 Redis 分布式锁防多实例重复扫表，超过最大重试次数（默认 5 次）转死信并上报 Gauge 指标。

### 3. 生产安全与发布部署韧性
- **零信任网关身份头防越权（Header Spoofing / IDOR）**：`AddUserId2HeaderFilter` 在网关入口无条件剥离外部客户端传入的全部 `userId` 请求头（覆盖未登录、已登录与异常分支），仅在 Sa-Token 鉴权通过后覆写可信 `userId`，彻底阻断身份伪造。
- **分级令牌桶限流与前端防御**：基于 Spring Cloud Gateway 原生 Redis + Lua `RequestRateLimiter`（已登录按 `userId`、未登录按 IP）分级限流（`auth` 5/s、`note`/`search` 50/s、其余 20/s），配合 429 统一 JSON 响应与前端 3.5s 冷却退避；ES 高亮采用纯分词 `<mark>` 渲染杜绝 XSS。
- **全仓优雅停机 + 刷盘 + T+1 对账**：全仓 12 个微服务统一开启 `server.shutdown: graceful`（`timeout-per-shutdown-phase: 30s`），8 个 `BufferTrigger` 消费者全部实现 `@PreDestroy` 停机刷盘，叠加 `noteflow-data-align` XXL-JOB 分片对账兜底 `kill -9`。

### 4. 全链路可观测性、增量搜索与游标分页
- **四端串联 `X-Trace-Id` 与业务指标**：Gateway → Servlet `MDC/TTL` → Feign → `MdcTaskDecorator` → RocketMQ 生产/消费消息头全链路透传 `X-Trace-Id`；六大核心服务暴露 `/actuator/prometheus` 指标并打通 `CountFeignApiFallback` 弱依赖降级。
- **Canal 容错与游标分页闭环**：`noteflow-search` 支持 `canal.enabled`（默认 `false`）条件装配与断线退避重连恢复位点；个人主页收藏/赞过列表基于 MySQL 联合索引游标分页并在 SQL 层实时过滤 `status` 与 `visible`。

---

## 压测与证伪结果

全部 25 轮 JMeter 对照压测脚本、造数工具、原始 `statistics.json` 与深度排障报告沉淀于 [perf/](perf/README.md)。

### 1. 热点笔记详情：两级缓存三组对照 & 并行聚合（`200 req/s` 恒压 / `200` 线程上限）

详见 [perf/docs/01-cache-and-parallel.md](perf/docs/01-cache-and-parallel.md)。

| 实验分组 | 场景说明 | 平均 RT | P95 RT | 稳态 DB 查询/请求 | 吞吐上限（200 线程） | 关键发现 |
| --- | --- | ---: | ---: | ---: | ---: | --- |
| **A · 直查库** | 关闭缓存，串行回源 | 7.9 ms | 9 ms | 1.00 | 231 req/s | 数据库成为硬瓶颈 |
| **B · 仅 Redis** | 单级分布式缓存 | 1.5 ms | 2 ms | 0 | 10,385 req/s | 存在网络 RTT 与单分片热点压力 |
| **C · 两级缓存** | Caffeine L1 + Redis L2 | **0.7 ms（-91%）** | **1 ms** | **0** | **15,431 req/s** | 排查并移除全量 JSON 同步日志后 P95 由 11ms 降至 1ms |
| **串行回源** | 关闭缓存，串行调 User + KV | 9.6 ms | 9 ms | 1.00 | — | 两次下游 RPC 串行叠加 |
| **并行聚合** | 关闭缓存，`noteDetailExecutor` 并行 | **5.9 ms（-38.5%）** | **7 ms（-22.2%）** | 1.00 | — | 隔离独立 IO 池（`core=32/max=64`）消除共享池排队 |

### 2. 高频点赞链路：方案证伪、异步削峰、死锁消除与吞吐调优（`320 req/s` 恒压）

详见 [perf/docs/02-like.md](perf/docs/02-like.md)。

| 对照实验 | 基准方案 | 对照 / 优化方案 | 实测量化结果 | 根因与工程决策 |
| --- | --- | --- | --- | --- |
| **查重数据结构证伪** | Redis Bloom | 64 位 Roaring Bitmap（`R64.*`） | 平均 RT **11.7 → 15.0 ms（+28%）**，1000 位内存 **3.3×** | 19 位雪花 ID 高位极度分散导致容器稀疏化，**否决直觉保留 Bloom** |
| **同步 vs 异步落库** | 同步写 MySQL | Bloom + ZSet + 顺序 MQ 异步落库 | 平均 RT **11.7 → 6.5 ms（-44%）**，P95 **20 → 11 ms（-45%）** | 写路径解耦，削峰平滑落库 |
| **消费吞吐调优** | `pullInterval = 1000 ms` | `pullInterval = 0` + 批量拉取 | 消费吞吐 **12.8 → 320+ 条/s（25×）** | 定位默认拉取间隔为真实消费瓶颈 |
| **死锁与终态一致** | 无序批量 upsert + 奇偶抵消 | 按 `(user_id, note_id)` 升序 + `createTime` 取最新 | 并发死锁 **55 → 0 次**；正反双组交替复测终态 **100% 一致** | 固定唯一索引加锁顺序 + 消除跨批次奇偶反转缺陷 |

<details>
<summary><b>可观测指标清单与真机联调闭环记录（点击展开）</b></summary>

#### 核心 Prometheus 业务指标（六大服务 `/actuator/prometheus`）

| 指标名称 | 所属服务 | 观测维度 |
| --- | --- | --- |
| `noteflow_note_detail_cache_requests_total{layer}` | `noteflow-note` | 笔记详情分层命中（`l1` / `l2` / `db` / `null_hit`） |
| `cache_*`（`noteflow_note_detail_local` / `noteflow_user_*_local` / `noteflow_comment_detail_local`） | `note` / `user` / `comment` | Caffeine 本地缓存命中、未命中、淘汰率 |
| `noteflow_threadpool_{active,pool_size,queue_size,queue_remaining}{pool}` | `noteflow-note` | `noteDetailExecutor` 与 `taskExecutor` 活跃度与队列积压 |
| `noteflow_mq_consume_messages_total` / `noteflow_mq_consume_duration` | `note` / `user-relation` / `comment` / `count` | 点赞/收藏、关注/取关、评论发布/点赞、点赞计数聚合 MQ 消费速率与耗时 |
| `noteflow_mq_retry_result_total` / `noteflow_mq_retry_{pending,dead_letter}_gauge` | `noteflow-comment` | 评论失败表补偿重试结果与待重试/死信积压量 |

#### 联机实证验收闭环
- [scripts/e2e/smoke_test.py](scripts/e2e/smoke_test.py) 覆盖验证码登录、用户主页脏缓存自愈、关注/粉丝计数回填、笔记更新边界、一级评论即时可见与分页切片、私密笔记可见性与缓存隔离全部通过；
- 六大业务服务实测抓取到非零 `noteflow_*` 与 `cache_*` 指标；同一 `X-Trace-Id` 在 Gateway → 异步线程池 → Feign → RocketMQ 消费端四端串联；
- 停机 `noteflow-count` 实测 `CountFeignApiFallback` 降级返回 `0` 且主流程保持 HTTP `200`；`noteflow-search` 默认 `canal.enabled=false` 零依赖容错启动通过。

</details>

> **口径声明**：以上 25 轮压测均在单节点应用 + 虚拟机中间件受控环境下完成，覆盖**笔记详情读**与**笔记点赞写**两条核心高并发链路；评论发布与搜索链路未执行独立 JMeter 压测，不外推为全站集群吞吐。

---

## 系统架构

```mermaid
flowchart LR
    subgraph Edge["接入与安全边界"]
        Client["noteflow-web (5173)<br/>Vue 3 + TS"]
        GW["noteflow-gateway (8000)<br/>零信任身份头 · Sa-Token · Lua 限流"]
        Client --> GW
    end

    subgraph Core["核心业务微服务"]
        Auth["auth (8081)<br/>登录 / 注册"]
        User["user (8083)<br/>资料 / 主页"]
        Note["note (8086)<br/>两级缓存 / 点赞收藏"]
        Comment["comment (8091)<br/>二级评论 / 补偿"]
        Relation["user-relation (8087)<br/>关注 / 粉丝"]
        Search["search (8090)<br/>ES / Canal"]
        OSS["oss (8082)<br/>MinIO / Aliyun"]
    end

    subgraph AsyncInfra["支撑服务 · 异步聚合与存储"]
        KV["kv (8084)<br/>Cassandra 正文"]
        ID["id-gen (8085)<br/>Leaf 号段"]
        MQ["RocketMQ<br/>事务 / 顺序 / 广播"]
        Count["count (8088)<br/>BufferTrigger 计数"]
        Align["data-align (8089)<br/>XXL-JOB 分片对账"]
        ES["Elasticsearch"]
        MySQL["MySQL 8"]
    end

    GW --> Auth & User & Note & Comment & Relation & Search & OSS
    Note --> KV & ID & MQ
    Comment --> MQ
    Relation --> MQ
    MQ --> Count & Align
    Search --> ES
    MySQL -. "Canal Binlog" .-> Search
```

### 高频点赞异步削峰与终态一致主链路

```mermaid
sequenceDiagram
    autonumber
    actor U as 用户
    participant GW as Gateway (8000)
    participant N as noteflow-note
    participant R as Redis (Bloom + ZSet)
    participant MQ as RocketMQ (顺序分区)
    participant C as LikeUnlikeConsumer
    participant DB as MySQL / Count

    U->>GW: POST /note/note/like (Bearer Token)
    GW->>GW: 剥离外部 userId 头 · Sa-Token 覆写可信 userId · Lua 限流 · 注入 X-Trace-Id
    GW->>N: 转发请求（可信 userId + X-Trace-Id）
    N->>R: Lua 脚本执行 Bloom 判重 + ZSet 写入（未命中才回源 DB）
    N->>MQ: asyncSendOrderly(hashKey=userId, Header 透传 X-Trace-Id)
    N-->>U: 立即返回成功（320 QPS 下平均 RT 6.5 ms）
    MQ->>C: 按 userId 队列顺序拉批（batchSize=30, pullInterval=0）
    C->>C: 恢复 TraceId · 令牌桶流控 · 按 createTime 合并终态 · 按 (user_id, note_id) 升序排序
    C->>DB: 批量 INSERT ... ON DUPLICATE KEY UPDATE（死锁 55 → 0）
    C->>DB: 发送计数 MQ → BufferTrigger 攒批更新 + T+1 分片对账兜底
```

<details>
<summary><b>深度设计文档与压测索引（点击展开）</b></summary>

| 主题 | 文档 | 说明 |
| --- | --- | --- |
| 7 项核心架构决策（ADR） | [docs/ARCHITECTURE_DECISIONS.md](docs/ARCHITECTURE_DECISIONS.md) | 两级缓存防击穿、Bloom 证伪、死锁与终态、BufferTrigger 与优雅停机、失败表补偿、Canal 容错与游标分页、零信任网关 |
| 缓存与并行压测报告 | [perf/docs/01-cache-and-parallel.md](perf/docs/01-cache-and-parallel.md) | A/B/C 三组对照、串行 vs 并行查询、日志与线程池瓶颈定位 |
| 点赞与证伪压测报告 | [perf/docs/02-like.md](perf/docs/02-like.md) | Bloom vs Roaring 证伪、同步 vs 异步、死锁消除、`pullInterval` 调优与终态复测 |
| 25 轮 JMeter 汇总页 | [perf/reports/index.html](perf/reports/index.html) | 原始 `statistics.json` 汇总索引与 [perf/README.md](perf/README.md) 复现指南 |
| 前端规范与联调归档 | [noteflow-web/README.md](noteflow-web/README.md) | 奶油黑咖设计语言、雪花 ID 防精度丢失与端到端真机验收记录 |
| 接口冒烟测试指南 | [scripts/e2e/README.md](scripts/e2e/README.md) | 零第三方依赖跨平台 Python 冒烟脚本 [smoke_test.py](scripts/e2e/smoke_test.py) |

</details>

---

## 快速启动

需 JDK 17、Maven 3.9+；前端需 Node.js 20+（推荐 22 LTS）。

### A · 零中间件编译与全仓单测（1 分钟验证）

```bash
git clone https://github.com/zzhyyds857857/NoteFlow.git
cd NoteFlow

# 后端：全仓 36 模块编译 + 40 个零依赖核心单元测试（113 用例，无需启动任何中间件）
mvn -B test

# 前端：Vitest 单元测试（3 文件 11 用例）+ TypeScript 类型检查 + 生产构建
cd noteflow-web && npm ci && npm run test && npx vue-tsc --noEmit && npm run build
```

### B · 后端微服务本地联机启动

1. **准备中间件与表结构**：启动 MySQL 8、Redis（含 RedisBloom 模块）、RocketMQ、Nacos（命名空间 `noteflow`）、Cassandra，按需启动 Elasticsearch / MinIO / Canal / XXL-JOB。全新环境导入 [sql/schema.sql](sql/schema.sql)（18 张业务表）与 [sql/leaf_schema.sql](sql/leaf_schema.sql)（Leaf 号段库）；存量库升级执行 [sql/migrations/](sql/migrations/)。
2. **环境配置**：公共配置默认指向 `127.0.0.1`，敏感密码放在未入库的 `application-dev.yml` / `leaf-dev.properties`（`noteflow-search` 与 `noteflow-oss` 提供 `application-dev.yml.example`），并支持通过环境变量 `NACOS_SERVER_ADDR`、`SENTINEL_DASHBOARD`、`REDIS_HOST`、`REDIS_PORT`、`REDIS_PASSWORD`、`ELASTICSEARCH_ADDRESS`、`CANAL_ENABLED` 覆盖。
3. **推荐启动顺序**：`user` → `kv` → `note` → `count` → `comment` → `user-relation` → `search` → `oss` → `auth` → `gateway`（`data-align`、`distributed-id-generator` 按需）。

笔记服务核心压测/运行开关（[noteflow-note/noteflow-note-biz/src/main/resources/config/application.yml](noteflow-note/noteflow-note-biz/src/main/resources/config/application.yml)，可在 `application-dev.yml` 覆盖）：

```yaml
noteflow:
  note:
    cache-mode: level2         # none | redis | level2
    parallel: true             # 详情是否并行调用下游（独立 noteDetailExecutor）
    like-check: bloom          # bloom | bitmap
    like-mode: async           # async | sync（sync 仅压测对照）
    consumer:
      rate-limit: 5000         # 每秒令牌数，支持 Nacos 热更新
      rate-limit-mode: per-message
      batch-size: 30
      pull-interval: 0
```

### C · 启动配套 Web 前端（`noteflow-web`）

默认通过 Vite 开发代理将 `/api/*` 转发至网关 `http://127.0.0.1:8000`；如需修改网关地址，可复制 [noteflow-web/.env.example](noteflow-web/.env.example) 为 `.env.local`。

```bash
cd noteflow-web
npm install
npm run dev   # http://localhost:5173
```

---

## 测试与回归

```bash
# 1. 后端全仓零依赖单元测试（与 GitHub Actions CI 完全一致：36 模块，40 测试类 / 113 用例）
mvn -B test

# 2. 前端单元测试、类型检查与构建（与 GitHub Actions CI 完全一致：3 测试文件 / 11 用例）
cd noteflow-web && npm run test && npx vue-tsc --noEmit && npm run build

# 3. 联机集群端到端接口冒烟（跨平台 Python 3.10+ 标准库，自动清理临时数据）
python scripts/e2e/smoke_test.py \
  --gateway http://127.0.0.1:8000 \
  --redis-host 127.0.0.1 --redis-port 6379 --redis-password "<YOUR_REDIS_PASSWORD>" \
  --phone-a "<AUTHOR_PHONE>" --phone-b "<VISITOR_PHONE>"
```

---

## 项目结构

```text
noteflow-gateway/                  网关（8000）：全服务路由、零信任身份头清洗、Sa-Token、Redis 分级限流
noteflow-auth/                     认证（8081）：登录、注册、验证码、账号注销
noteflow-oss/                      存储（8082）：MinIO / 阿里云 OSS 策略上传
noteflow-user/                     用户（8083）：资料、主页信息、用户计数聚合与脏缓存自愈
noteflow-kv/                       短文本（8084）：Cassandra 承载笔记与评论正文
noteflow-distributed-id-generator/ 分布式 ID（8085）：Leaf 号段模式发号
noteflow-note/                     笔记核心（8086）：发布事务、两级缓存详情、点赞收藏、三 Tab 游标分页
noteflow-user-relation/            用户关系（8087）：关注/取关顺序落库、关注与粉丝列表
noteflow-count/                    计数服务（8088）：BufferTrigger 聚合计数与弱依赖 Fallback
noteflow-data-align/               数据对账（8089）：XXL-JOB 分片重算日增量计数
noteflow-search/                   搜索服务（8090）：Elasticsearch 检索与 Canal 断线重连同步
noteflow-comment/                  评论服务（8091）：二级评论、热度计算、点赞落库与失败表补偿
noteflow-framework/                公共 Starter：通用返回/异常、TraceId/UserId 上下文、操作日志、Jackson
noteflow-web/                      配套前端（5173）：Vue 3 + TS + Vite 6 + Pinia + Tailwind CSS v4
docs/                              7 项架构决策 ADR、品牌 Logo 与 2x Retina 实机截图
perf/                              25 轮 JMeter 压测报告、.jmx 脚本、造数工具与深度分析文档
scripts/e2e/                       跨平台接口冒烟回归脚本
sql/                               全量 18 表建表脚本、Leaf 号段库脚本与增量索引迁移
```

---

## 范围与限制

- **业务范围边界**：本项目聚焦 UGC 内容社区的高并发读写治理、缓存/数据库最终一致性与可观测性闭环；内容风控敏感词审核流（`t_note.status=0` 仅预留状态位）与关注流推拉结合 Feed 引擎未在当前版本实现。
- **评测与压测边界**：25 轮 JMeter 对照压测覆盖笔记详情与点赞链路（单机/虚拟机受控环境），评论发布、搜索与多实例集群压测未执行，报告数字仅代表对应实验基准下的对照增益。
- **生产部署与安全未验证项**：
  - 当前网关白名单为联调便利放行了 `/actuator/prometheus` 等监控端点；生产部署应通过独立内网管理端口（`management.server.port`）或内网白名单抓取，禁止公网网关暴露；
  - 下游微服务依赖网关零信任边界与内网 VPC 隔离，未引入内部服务间签名/mTLS 鉴权；短信验证码防刷仅做网关按 IP 限流，生产需叠加手机号冷却与图形验证码；
  - 未提供 9 中间件一体化的容器编排清单与公网 TLS/WAF 加固，请勿直接将默认配置暴露至公网生产环境。

## 许可

本项目采用 [MIT](LICENSE) 开源许可协议。
