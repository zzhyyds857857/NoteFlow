# NoteFlow

面向创作者与社区用户的内容分享微服务平台，覆盖图文/视频笔记发布、点赞收藏、二级评论、关注关系与全文搜索。项目围绕**高并发读写治理**与**分布式最终一致性**演进，所有核心性能优化均配有 JMeter 对照压测数据、故障排查记录与自动化单元测试。

> **技术栈**：Java 17 · Spring Boot 3 · Spring Cloud Alibaba（Nacos / Sentinel / Gateway） · MySQL / MyBatis-Plus · Redis（Caffeine + Redis 两级缓存 / Bloom / Lua 令牌桶） · Cassandra · RocketMQ · Elasticsearch · Canal · XXL-JOB · Sa-Token · BufferTrigger

---

## 核心量化成果（一目了然）

| 优化场景 | 核心方案 | 实测效果（对照实验） | 关键排查与工程收获 |
|---|---|---|---|
| **热点笔记查询** | Caffeine L1 + Redis L2 + SingleFlight + 互斥锁 + 并行 RPC | 200 QPS 恒压：平均 RT **7.9ms → 0.7ms（-91%）**，P95 **9ms → 1ms**，稳态 DB 查询 **1.0 → 0 次/请求**；吞吐上限 **231 → 15,431 QPS**（峰值） | 定位全量 JSON 同步日志瓶颈（P95 11→1ms）；隔离详情并行线程池 `noteDetailExecutor` 解决共享池排队 |
| **详情并行聚合** | `CompletableFuture` 并行查用户服务 + Cassandra 正文 | 关闭缓存下平均 RT **9.6ms → 5.9ms（-38.5%）**，P95 **9ms → 7ms（-22.2%）** | 实测共享业务线程池（`core=10`）在高并发下成为瓶颈，拆出独立 IO 池（`core=32/max=64`） |
| **高频点赞异步落库** | Redis Bloom + ZSet + RocketMQ 顺序消息 + 消费端批量 upsert | 320 QPS 恒压：接口平均 RT **11.7ms → 6.5ms（-44%）**，P95 **20ms → 11ms（-45%）** | 定位 `pullInterval=1000` 瓶颈，调为 `0` 吞吐提升 **25 倍**（12.8 → 320+ 条/s） |
| **死锁消除与终态一致** | 批量 upsert 前按 `(user_id, note_id)` 排序；批次内按 `createTime` 取最新 | 唯一索引交叉加锁死锁 **55 次 → 0 次**；快速点赞/取消交替正反双组实机复测终态 **100% 一致** | 发现并修复原消费端“奇偶抵消”跨批次导致终态反转的真实缺陷 |
| **数据结构方案证伪** | 对比 Redis Bloom 与 64 位 Roaring Bitmap（`R64.*`） | Roaring 平均 RT **11.7 → 15.0ms（+28%）**，1000 位内存增至 **3.3 倍**，最终保留 Bloom | 用实测数据否掉直觉：19 位雪花 ID 偏移导致 Roaring 容器高度稀疏化 |

---

## 界面实机预览（`noteflow-web`）

> 奶油黑咖（Warm Neutrals / Espresso）设计语言，以下截图均采集自 `1440×900` 联机真机环境（经网关 `8000` 对接全量后端微服务）：

| 发现流与多维筛选 | 双栏笔记详情与二级评论 | 个人主页三 Tab（笔记 / 收藏 / 赞过） |
|---|---|---|
| ![发现页](docs/images/discover.png) | ![笔记详情弹窗](docs/images/note-detail.png) | ![个人主页三 Tab](docs/images/profile-tabs.png) |

---

## 系统架构

```mermaid
flowchart LR
    Client["客户端"] --> GW["noteflow-gateway (8000)<br/>Sa-Token 鉴权 · Redis 分级令牌桶限流"]

    GW --> Auth["noteflow-auth (8081)<br/>登录 / 注册"]
    GW --> User["noteflow-user (8083)<br/>用户资料 / 计数"]
    GW --> Note["noteflow-note (8086)<br/>笔记 / 详情缓存 / 点赞收藏"]
    GW --> Comment["noteflow-comment (8091)<br/>二级评论 / 热度 / 补偿"]
    GW --> Relation["noteflow-user-relation (8087)<br/>关注 / 粉丝"]
    GW --> Search["noteflow-search (8090)<br/>ES 搜索 / Canal 同步"]
    GW --> OSS["noteflow-oss (8082)<br/>MinIO / 阿里云 OSS"]

    Note --> KV["noteflow-kv (8084)<br/>Cassandra 正文"]
    Note --> ID["noteflow-id-gen (8085)<br/>Leaf 号段"]
    Note --> MQ["RocketMQ<br/>事务消息 / 顺序消息 / 广播失效"]
    Comment --> MQ
    Relation --> MQ

    MQ --> Count["noteflow-count (8088)<br/>BufferTrigger 聚合计数"]
    MQ --> Align["noteflow-data-align (8089)<br/>XXL-JOB 分片对账"]
    Search --> ES["Elasticsearch"]
    MySQL["MySQL"] -. "Canal Binlog" .-> Search
```

---

## 核心设计亮点

### 1. 热点读治理：两级缓存 + 防穿透/击穿/雪崩 + 线程池隔离
- **两级缓存与防击穿（`NoteDetailCacheManager`）**：Caffeine 本地一级 + Redis 分布式二级；随机 TTL 防雪崩；短 TTL 空值占位防穿透（命中空值与查库语义一致，统一抛 `NOTE_NOT_FOUND`）；未命中时采用 **进程内 SingleFlight + 跨实例 Redis 互斥锁（Double-Check + Lua 令牌校验安全释放）**防止热点 Key 击穿。
- **并行查询与线程池隔离**：笔记详情通过 `CompletableFuture` 并行聚合用户服务与 Cassandra 正文，使用独立的 IO 密集型 `noteDetailExecutor`（`core=32, max=64`），与旁路异步 `taskExecutor` 隔离。
- **跨库最终一致**：发布带正文笔记走 RocketMQ 事务消息 + 本地事务状态回查，本地写库回滚时明确返回 `NOTE_PUBLISH_FAIL`。

### 2. 高频写削峰：Bloom + ZSet + 顺序消息 + 死锁消除
- **读少写快**：点赞先经 Redis Bloom 过滤器快速判重，再校验/更新 ZSet，未命中才回源 MySQL；写 Redis 后发按 `userId` 分区的 RocketMQ 顺序消息立即返回。
- **消费端一致性与吞吐调优**：同批次按 `createTime` 保留同 `(userId, noteId)` 最新态（替代原奇偶抵消逻辑）；批量 `INSERT ... ON DUPLICATE KEY UPDATE` 前按 `(user_id, note_id)` 升序排序彻底消除死锁；支持 `per-message` 令牌桶流控与 Nacos 动态监听热更新阈值（按当前 profile 自动拼装 DataId）。

### 3. 计数聚合、优雅停机刷盘与 T+1 分片对账
- **写聚合与优雅停机刷盘**：点赞、收藏、评论、粉丝数及评论热度/首条回复更新共 8 个异步消费链路均经快手 `BufferTrigger` 按「最多 1000 条或 1 秒」攒批聚合后写 Redis 并批量落库，且全部补充 `@PreDestroy` 优雅停机钩子调用 `bufferTrigger.manuallyDoTrigger()` 刷出内存中残留批次。
- **最终一致兜底**：`noteflow-data-align` 通过 XXL-JOB 分片任务按日重算当日有变更的笔记/用户计数，形成「优雅停机刷盘 + T+1 分片对账」双保险。

### 4. 消息补偿高可用、网关分级限流与增量搜索
- **评论可靠投递**：异步发 MQ 失败先走 Spring Retry，仍失败写入 `t_mq_send_fail`；`MqRetryJob` 通过 **Redis 分布式锁**防止多实例重复扫表，单条记录重试达上限（默认 5 次）转死信状态并告警，配合消费端 `INSERT IGNORE` 实现幂等落库。
- **网关分级限流**：`noteflow-gateway` 基于 Spring Cloud Gateway 原生 Redis + Lua `RequestRateLimiter`（已登录按 `userId`、未登录按客户端 IP），按业务特征分级限流（`auth` 5/s、`note`/`search` 50/s、其余 20/s），并由 `RateLimitResponseFilter` 统一包装 429 JSON 响应。
- **搜索同步与断线容错**：`noteflow-search` 支持 `canal.enabled`（默认 `false`）条件装配与启动地址防御校验，`CanalSchedule` 区分连接异常与业务异常，断线自动退避重连恢复订阅与位点。

### 5. 全链路可观测性、韧性治理与领域分层
- **全链路 TraceId 透传**：`noteflow-gateway`（`TraceIdGlobalFilter`）生成/复用 `X-Trace-Id` 并回写响应头 → Servlet 过滤器写入 `MDC` 与 `TransmittableThreadLocal` → `FeignRequestInterceptor` 透传下游 → `MdcTaskDecorator` 透传至 `CompletableFuture` 与自定义异步线程池 → RocketMQ 生产/消费端经消息头透传，全仓 `logback-spring.xml` 统一输出 `[%X{traceId:-}]`。
- **Actuator + Prometheus 核心业务指标**（覆盖 `gateway` / `user` / `note` / `user-relation` / `count` / `comment` 六大核心服务，暴露 `/actuator/health`、`/actuator/info`、`/actuator/prometheus`）：

| 指标名称 | 所属服务 | 观测维度 |
|---|---|---|
| `noteflow_note_detail_cache_requests_total{layer}` | `noteflow-note` | 笔记详情分层命中（`l1` / `l2` / `db` / `null_hit`） |
| `cache_*`（`noteflow_note_detail_local` / `noteflow_user_*_local` / `noteflow_comment_detail_local`） | `note` / `user` / `comment` | Caffeine 本地缓存命中、未命中、淘汰率 |
| `noteflow_threadpool_{active,pool_size,queue_size,queue_remaining}{pool}` | `noteflow-note` | `noteDetailExecutor` 与 `taskExecutor` 活跃度与队列积压 |
| `noteflow_mq_consume_messages_total` / `noteflow_mq_consume_duration` | `note` / `user-relation` / `comment` / `count` | 点赞/收藏落库、关注/取关落库、评论入库、点赞计数聚合 MQ 消费速率与耗时 |
| `noteflow_mq_retry_result_total` / `noteflow_mq_retry_{pending,dead_letter}_gauge` | `noteflow-comment` | 评论失败表补偿重试结果与待重试/死信积压量 |

- **超时、降级与领域分层**：核心调用方统一配置 OpenFeign 连接/读超时（`2s/3s`）并打通 `CountFeignApiFallback` 弱依赖降级（强依赖保持快速失败）；`NoteServiceImpl` 与 `CommentServiceImpl` 按命令/查询/互动（点赞）拆分为薄门面 + 高内聚领域服务（其中评论查询进一步细拆为 `CommentOneLevelQueryService`、`CommentChildQueryService` 与 `CommentCacheSyncService`），`UserCacheManager` / `CommentCacheManager` / `NoteDetailCacheManager` 独立组件化；`bootstrap.yml` 默认指向 `127.0.0.1`、`leaf.properties` 与业务配置全面支持环境变量与本地 `*-dev` 覆写脱敏。
- **Phase 2 & Phase 3 联机实证验收闭环**：已完成全链路真机联调留证——① [`scripts/e2e/smoke_test.py`](scripts/e2e/smoke_test.py) 核心回归场景全部通过；② 六大业务服务 `/actuator/prometheus` 实测采集到真实非零 `noteflow_*` 与 `cache_*` 指标（含 `CollectUnCollectTopic` 与 `FollowUnfollowTopic` 消费指标）；③ 同一 `X-Trace-Id` 在 Gateway → 异步线程池 → Feign → RocketMQ 消费端四端串联；④ 临时停掉 `noteflow-count` 验证 `CountFeignApiFallback` 降级为 `0` 且主流程 HTTP 200；⑤ `noteflow-search` 默认 `canal.enabled=false` 零配置容错启动通过；⑥ 前端 `noteflow-web` 发现页筛选浮层、双栏详情评论区、个人主页「笔记 / 收藏 / 赞过」三 Tab 游标分页与私密角标实时同步全部真机验收通过。

---

## 架构决策、压测证据与排查文档

全部架构决策记录（ADR）、压测脚本、造数工具、25 轮 `statistics.json` 与深度分析报告位于 `docs/` 与 `perf/` 目录：

| 文档 / 入口 | 内容说明 |
|---|---|
| [docs/ARCHITECTURE_DECISIONS.md](docs/ARCHITECTURE_DECISIONS.md) | 7 项核心架构设计决策（ADR）：两级缓存防击穿、Bloom 证伪、死锁与终态一致、BufferTrigger 停机刷盘与对账、失败表补偿、Canal 容错与游标分页 |
| [perf/docs/01-cache-and-parallel.md](perf/docs/01-cache-and-parallel.md) | 两级缓存三组对照（A/B/C）、串行 vs 并行查询、日志与线程池瓶颈定位 |
| [perf/docs/02-like.md](perf/docs/02-like.md) | Bloom vs Roaring 实测证伪、同步 vs 异步、死锁消除、`pullInterval` 调优、终态修复与双组实机复测 |
| [perf/reports/index.html](perf/reports/index.html) | 25 轮 JMeter 压测汇总页与原始 `statistics.json` 索引 |
| [perf/README.md](perf/README.md) | 压测脚本（`perf/scripts/`）与造数/工具脚本（`perf/assets/`）复现指南 |

---

## 模块一览

| 模块 | 端口 | 职责 |
|---|---:|---|
| `noteflow-gateway` | 8000 | 网关：全服务路由（含搜索）、Sa-Token 鉴权、Redis 分级令牌桶限流 |
| `noteflow-auth` | 8081 | 认证：登录、注册、验证码、账号注销 |
| `noteflow-oss` | 8082 | 对象存储：MinIO / 阿里云 OSS 上传 |
| `noteflow-user` | 8083 | 用户：资料、主页信息、用户计数聚合展示 |
| `noteflow-kv` | 8084 | 短文本存储：Cassandra 承载笔记/评论正文 |
| `noteflow-distributed-id-generator` | 8085 | 分布式 ID：Leaf 号段模式 |
| `noteflow-note` | 8086 | 笔记核心：发布、两级缓存详情、点赞/收藏、缓存失效 |
| `noteflow-user-relation` | 8087 | 关系：关注、取关、关注/粉丝列表 |
| `noteflow-count` | 8088 | 计数：BufferTrigger 聚合更新笔记/用户/评论计数 |
| `noteflow-data-align` | 8089 | 对账：XXL-JOB 分片重算日增量计数 |
| `noteflow-search` | 8090 | 搜索：Elasticsearch 检索 + Canal 增量同步 |
| `noteflow-comment` | 8091 | 评论：二级评论、热度计算、异步落库与失败表补偿 |
| `noteflow-framework` | - | 公共组件：通用返回/异常、上下文透传、操作日志、Jackson |
| `noteflow-web` | 5173 | Web 前端：Vue 3 + TS + Vite + Tailwind CSS v4 配套社区客户端（经 `/api` 代理至网关 8000） |

---

## 快速开始与测试

### 1. 初始化数据库与中间件
- 中间件：MySQL 8（业务库 `noteflow` + Leaf 号段库 `leaf`）、Redis（需 RedisBloom 模块）、RocketMQ、Nacos（命名空间 `noteflow`）、Cassandra、Elasticsearch（搜索按需）、XXL-JOB（对账按需）。
- 导入表结构：全新环境执行 [`sql/schema.sql`](sql/schema.sql)（18 张核心业务表）与 [`sql/leaf_schema.sql`](sql/leaf_schema.sql)（`leaf.leaf_alloc` 分布式号段表）；存量库升级执行 [`sql/migrations/`](sql/migrations/)。
- 环境配置：各服务敏感配置放在未入库的 `application-dev.yml`（及按需创建的 `bootstrap-dev.yml`；`noteflow-search` 与 `noteflow-oss` 提供 `application-dev.yml.example` 示例），公共配置默认指向 `127.0.0.1`，支持环境变量覆盖：`NACOS_SERVER_ADDR`、`SENTINEL_DASHBOARD`、`REDIS_HOST`、`REDIS_PORT`、`REDIS_PASSWORD`、`ELASTICSEARCH_ADDRESS`、`CANAL_ENABLED`。

### 2. 编译与核心单元测试（零外部中间件依赖）

```bash
# 全仓编译
mvn clean install -DskipTests

# 运行全部 38 个后端核心单元测试（107 用例，覆盖全仓全部业务模块与公共工具，同步接入 .github/workflows/ci.yml）
mvn test -pl noteflow-framework/noteflow-common,noteflow-framework/noteflow-spring-boot-starter-biz-context,noteflow-gateway,noteflow-auth,noteflow-oss/noteflow-oss-biz,noteflow-kv/noteflow-kv-biz,noteflow-distributed-id-generator/noteflow-distributed-id-generator-biz,noteflow-user/noteflow-user-biz,noteflow-user-relation/noteflow-user-relation-biz,noteflow-count/noteflow-count-biz,noteflow-note/noteflow-note-biz,noteflow-data-align,noteflow-search/noteflow-search-biz,noteflow-comment/noteflow-comment-biz -am \
  -Dtest="NumberUtilsTest,TraceIdContextTest,TraceIdGlobalFilterTest,RateLimiterConfigTest,AuthServiceImplTest,VerificationCodeServiceImplTest,FileStrategyAndServiceTest,NoteContentServiceImplTest,CommentContentServiceImplTest,SaveNoteContentConsumerTest,PropertyFactoryTest,UserCacheManagerTest,UserServiceImplTest,RelationServiceImplTest,FollowUnfollowConsumerTest,UserCountServiceImplTest,CountFeignApiFallbackTest,CountNoteLikeConsumerTest,CountFansConsumerTest,CountBufferTriggerShutdownTest,NoteDetailCacheManagerTest,NoteObservabilityMetricsTest,LikeUnlikeNoteConsumerTest,CollectUnCollectNoteConsumerTest,NoteServiceImplTest,NoteLikeCountShardingXxlJobTest,FansCountShardingXxlJobTest,CanalScheduleTest,CanalClientTest,SearchNoteServiceImplTest,MqRetryJobTest,HeatCalculatorTest,CommentCacheManagerTest,CommentServiceImplTest,CommentChildQueryServiceTest,Comment2DBConsumerTest,DeleteCommentConsumerTest,CommentBufferTriggerShutdownTest" \
  -Dsurefire.failIfNoSpecifiedTests=false -DfailIfNoTests=false
```

> 集群启动后可使用跨平台接口冒烟脚本做全链路回归验收，用法见 [`scripts/e2e/README.md`](scripts/e2e/README.md)。

### 3. 启动顺序与关键开关
- 推荐启动顺序：`user` → `kv` → `note` → `count` → `comment` → `user-relation` → `search` → `oss` → `auth` → `gateway`（`data-align`、`distributed-id-generator` 按需）。
- 笔记服务压测/运行开关（`noteflow-note-biz/src/main/resources/config/application.yml`，可在 `application-dev.yml` 覆盖）：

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

### 4. 启动配套 Web 前端（`noteflow-web`）

> 需 Node.js 20+（推荐 22 LTS）。默认通过 Vite 开发代理将 `/api/*` 转发至网关 `http://127.0.0.1:8000`，如需修改网关地址可复制 [`noteflow-web/.env.example`](noteflow-web/.env.example) 为 `.env.local`。完整前端架构、奶油黑咖设计规范与端到端联调归档见 [`noteflow-web/README.md`](noteflow-web/README.md)。

```bash
cd noteflow-web
npm install
npm run dev          # 启动本地开发服务器 (http://localhost:5173)

# 单元测试、类型检查与生产构建
npm run test
npx vue-tsc --noEmit
npm run build
```
