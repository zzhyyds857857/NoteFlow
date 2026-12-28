# NoteFlow 架构设计决策与技术取舍（ADR）

> 本文档面向技术评审与面试深挖，系统沉淀 NoteFlow 在高并发读写、分布式最终一致性、异步削峰、搜索同步与全链路治理中的 **7 项核心架构决策**。每一项均给出背景约束、备选方案对比、最终选型、真实代码入口与可验证的量化/故障边界。

---

## ADR-01：笔记详情两级缓存、防击穿与线程池隔离

- **问题背景**：社区内容读远大于写，单篇爆款笔记可能承受数千 QPS 瞬时读取；同时笔记详情需聚合 MySQL 元数据、用户服务资料与 Cassandra 正文，单次串行回源 RT 达 `9.6 ms`。
- **备选方案对比**：
  - 仅 Redis 缓存：200 QPS 恒压 RT `1.5 ms`、峰值 `10,385 QPS`，但热点 Key 存在 Redis 网络 RTT 与单分片热点压力。
  - Caffeine 本地 L1 + Redis L2：峰值提升至 `15,431 QPS`、平均 RT `0.7 ms`（P95 `1 ms`），需解决本地缓存一致性与热点失效击穿。
- **最终决策**：
  1. **两级缓存 + 广播失效**：`NoteDetailCacheManager` 管理 Caffeine L1 + Redis L2；编辑/删除/切换可见范围时通过 Redis 删除 + 延迟双删 MQ + RocketMQ **广播模式**（`TOPIC_DELETE_NOTE_LOCAL_CACHE`）清理所有实例本地缓存。
  2. **防穿透 / 防击穿 / 防雪崩**：查无记录写入短 TTL 空值占位（命中空值与查库语义一致，统一抛 `NOTE_NOT_FOUND`）；未命中时先走**进程内 SingleFlight（按 `noteId` 合并同 JVM 并发回源）**，再走 **Redis 分布式互斥锁 + Double-Check + Lua 令牌校验安全释放**；Redis TTL 采用基础值 + 随机抖动打散。
  3. **可见性后置校验**：私密笔记详情不因查看者身份拆分多份缓存，统一在缓存返回后执行 `checkNoteVisibleFromVO`，避免并发回源串权。
  4. **IO 线程池隔离**：详情并行 RPC 使用独立的 `noteDetailExecutor`（`core=32, max=64`），与旁路异步 `taskExecutor` 隔离，消除压测中定位到的共享池排队瓶颈。
- **源码入口**：
  - `noteflow-note/noteflow-note-biz/src/main/java/com/zzh/noteflow/note/biz/cache/NoteDetailCacheManager.java`
  - `noteflow-note/noteflow-note-biz/src/main/java/com/zzh/noteflow/note/biz/service/impl/NoteQueryService.java`
- **量化证据与边界**：详见 [perf/docs/01-cache-and-parallel.md](../perf/docs/01-cache-and-parallel.md)。多实例 L1 存在毫秒级广播失效窗口，对社区阅读场景可接受。

---

## ADR-02：点赞查重数据结构证伪——保留 Redis Bloom 而非 Roaring Bitmap

- **问题背景**：Redis Bloom Filter 不支持单元素删除（取消点赞后存在假阳性，需要 ZSet / DB 二次确认），直觉上 64 位 Roaring Bitmap（`R64.*`）支持精确增删，似乎更优。
- **实测对比（320 QPS 恒压，同硬件环境）**：
  - Redis Bloom：平均 RT `11.7 ms`；
  - Redis Roaring Bitmap（`R64.*`）：平均 RT `15.0 ms`（**+28%**），1000 位场景内存膨胀至 **3.3 倍**。
- **根因分析**：笔记 ID 为 19 位雪花算法生成的长整型，高 48 位分布极度分散，导致 Roaring Bitmap 无法聚合成紧凑 Array/Bitmap Container，退化为大量稀疏容器与高层索引树开销。
- **最终决策**：保留 **Redis Bloom + 用户最近点赞 ZSet（100 条）+ DB 兜底** 的三层校验体系；仅通过配置项 `noteflow.note.like-check` 保留 `bitmap` 作为对照开关。
- **源码入口**：
  - `noteflow-note/noteflow-note-biz/src/main/java/com/zzh/noteflow/note/biz/service/impl/NoteLikeFilterHelper.java`
  - `noteflow-note/noteflow-note-biz/src/main/java/com/zzh/noteflow/note/biz/service/impl/NoteInteractionService.java`
- **量化证据**：详见 [perf/docs/02-like.md](../perf/docs/02-like.md)。

---

## ADR-03：高频写削峰、顺序消息、排序防死锁与终态合并

- **问题背景**：同步写库在 320 QPS 下平均 RT `11.7 ms`、P95 `20 ms`，且高并发批量 `INSERT ... ON DUPLICATE KEY UPDATE` 出现 55 次 MySQL 死锁；此外，消费端初版“同批次奇偶次抵消”在跨批次切分时会发生终态反转。
- **最终决策**：
  1. **按流量梯度差异化治理**：
     - 高频点赞（`LikeUnlikeNoteConsumer`）：`DefaultMQPushConsumer` 手动拉批（`batchSize=30`, `pullInterval=0`）+ 按 `userId` 分区顺序消息 + `per-message` Guava `RateLimiter`（支持 Nacos 监听动态调速）+ 批次内按 `createTime` 保留 `(userId, noteId)` 最新态 + **批量 upsert 前按 `(user_id, note_id)` 升序排序**固定加锁顺序。
     - 中低频收藏/关注（`CollectUnCollectNoteConsumer` / `FollowUnfollowConsumer`）：保持 `@RocketMQMessageListener(consumeMode = ORDERLY)` 单条顺序消费 + 生产端按 `userId` 调用 `asyncSendOrderly`，同步对齐 UTF-8 编码、`X-Trace-Id` 透传与 Micrometer 指标，避免对中低频链路过度工程化。
  2. **跨库写一致性**：带正文笔记发布走 RocketMQ 事务消息 + `PublishNote2DBLocalTransactionListener` 本地事务回查，MySQL 写库回滚时显式抛出 `NOTE_PUBLISH_FAIL`，不静默返回成功。
- **源码入口**：
  - `noteflow-note/noteflow-note-biz/src/main/java/com/zzh/noteflow/note/biz/consumer/LikeUnlikeNoteConsumer.java`
  - `noteflow-note/noteflow-note-biz/src/main/java/com/zzh/noteflow/note/biz/consumer/CollectUnCollectNoteConsumer.java`
  - `noteflow-user-relation/noteflow-user-relation-biz/src/main/java/com/zzh/noteflow/user/relation/biz/consumer/FollowUnfollowConsumer.java`
- **量化证据与边界**：死锁 **55 → 0 次**，消费吞吐 **12.8 → 320+ 条/s（25 倍）**，快速交替点赞/取消正反双组终态 **100% 一致**。

---

## ADR-04：计数写聚合、优雅停机刷盘与 T+1 分片对账

- **问题背景**：点赞、收藏、评论、粉丝数以及评论热度/首条回复更新如逐条直写 MySQL，会产生大量热点行锁竞争。
- **最终决策（双保险最终一致）**：
  1. **内存攒批聚合**：全仓 8 个聚合消费者采用快手 `BufferTrigger`（上限 1000 条或 1 秒触发一次）合并同目标计数增量后再写 Redis Hash 与异步落库。
  2. **优雅停机防丢**：全仓 12 个微服务统一开启 `server.shutdown: graceful`（`timeout-per-shutdown-phase: 30s`）确保 `SIGTERM` 滚动发布时先停接新流量并等待在途 HTTP 请求完成，同时全部 8 个 `BufferTrigger` 消费者补齐 `@PreDestroy` 钩子调用 `bufferTrigger.manuallyDoTrigger()` 刷出内存残留批次。
  3. **T+1 分布式分片对账**：应对进程 `kill -9`、宕机或 MQ 异常丢失，`noteflow-data-align` 通过 XXL-JOB 广播分片任务按日重算当日发生过变更的用户/笔记计数并覆写校准。
- **源码入口**：
  - `noteflow-count/noteflow-count-biz/src/main/java/com/zzh/noteflow/count/biz/consumer/`
  - `noteflow-comment/noteflow-comment-biz/src/main/java/com/zzh/noteflow/comment/biz/consumer/`
  - `noteflow-data-align/src/main/java/com/zzh/noteflow/data/align/job/`
- **故障边界**：极端 `kill -9` 场景下最多丢失停机前 1 秒内的实时计数增量，并在次日对账窗口内自动收敛。

---

## ADR-05：评论可靠投递——本地失败表补偿 + 分布式锁防重 + 死信熔断

- **问题背景**：发布评论采用异步发 MQ 削峰，若 RocketMQ Broker 短暂抖动，仅靠内存重试会丢失评论。
- **最终决策**：
  1. 异步发送异常先经 Spring Retry 轻量重试；
  2. 仍失败则持久化至 `t_mq_send_fail`（`status=0` 待重试）；
  3. 定时任务 `MqRetryJob` 获取 **Redis 分布式锁**防多实例并发重复扫表，按批捞取失败消息重投；单条超过最大重试次数（默认 5 次）转 `status=2`（死信待人工介入）并上报 Micrometer 指标 `noteflow_mq_retry_dead_letter_gauge`，避免坏消息无限重试拖垮扫表；
  4. 下游 `Comment2DBConsumer` 批量写入配合唯一键幂等，允许安全重投。
- **源码入口**：
  - `noteflow-comment/noteflow-comment-biz/src/main/java/com/zzh/noteflow/comment/biz/job/MqRetryJob.java`
  - `noteflow-comment/noteflow-comment-biz/src/main/java/com/zzh/noteflow/comment/biz/consumer/Comment2DBConsumer.java`

---

## ADR-06：增量搜索容错与个人主页游标分页闭环

- **搜索同步容错（`noteflow-search`）**：
  - 引入 `canal.enabled`（默认 `false`）条件装配，解决未部署 Canal 环境下搜索服务无法启动与 `canal.address` 缺省直接 NPE 的耦合问题；
  - `CanalSchedule` 区分连接异常（`CanalClientException`）与业务处理异常：业务异常 `rollback(batchId)` 保证位点不丢，连接断开时执行 `disconnect -> backoff -> connect -> subscribe -> rollback` 退避重连，防止 100ms 调度打爆日志。
- **个人主页三 Tab 游标分页（`noteflow-note` + `noteflow-web`）**：
  - 已发布列表基于 `t_note.id DESC` 游标分页（作者本人直查 DB 含私密笔记且不读写共享公开缓存，他人走公开缓存）；
  - 收藏/赞过列表**不以 Redis ZSet（仅存最近 100/300 条且有 TTL）为主分页源**，而是基于 `t_note_collection` / `t_note_like` 联合索引 `(user_id, status, id)` 做 `INNER JOIN t_note` 按 `rel.id DESC` 游标分页，SQL 层强制过滤 `n.status = 1 AND (n.visible = 0 OR n.creator_id = #{loginUserId})`，并并行调用 `userRpcService.findByIds` 与 `countRpcService.findByNoteIds` 聚合多作者信息与计数。
- **源码入口**：
  - `noteflow-search/noteflow-search-biz/src/main/java/com/zzh/noteflow/search/canal/CanalClient.java`
  - `noteflow-search/noteflow-search-biz/src/main/java/com/zzh/noteflow/search/canal/CanalSchedule.java`
  - `noteflow-note/noteflow-note-biz/src/main/java/com/zzh/noteflow/note/biz/service/impl/NoteQueryService.java`
  - `sql/migrations/20261228_add_collection_like_cursor_indexes.sql`

---

## ADR-07：网关分级限流、全链路 TraceId 与弱依赖降级

- **网关零信任身份头与分级限流**：`AddUserId2HeaderFilter` 在入口无条件剥离外部客户端传入的 `userId` 请求头（覆盖未登录、已登录与异常分支），仅在 Sa-Token 鉴权通过后覆写可信 `userId`，杜绝 Header Spoofing / IDOR 水平越权；同时基于 Spring Cloud Gateway 原生 Redis + Lua `RequestRateLimiter`，已登录按 `userId`、未登录按客户端 IP 限流；按业务特征分级（`auth` 5 req/s、`note`/`search` 50 req/s、其余 20 req/s），`RateLimitResponseFilter` 统一包装 429 JSON 响应，前端 `request.ts` 内置 3.5 秒冷却防 Toast 刷屏。
- **全链路 TraceId 透传**：`TraceIdGlobalFilter` 生成/透传 `X-Trace-Id` 并回写响应头 → Servlet Filter 写入 `TransmittableThreadLocal` + `MDC` → `FeignRequestInterceptor` 透传下游 RPC → `MdcTaskDecorator` 透传异步线程池与 `CompletableFuture` → RocketMQ 生产/消费端通过 `UserProperty` 透传。
- **强弱依赖分级降级**：强依赖（用户认证、笔记主体、KV 正文）保留快速失败；弱依赖（`CountFeignApiFallback` 计数查询）接入 OpenFeign + Sentinel 降级返回 `0` 兜底，确保计数服务短暂不可用时主页与列表主流程仍 HTTP 200 可用。
- **源码入口**：
  - `noteflow-gateway/src/main/java/com/zzh/noteflow/gateway/filter/AddUserId2HeaderFilter.java`
  - `noteflow-gateway/src/main/java/com/zzh/noteflow/gateway/filter/TraceIdGlobalFilter.java`
  - `noteflow-gateway/src/main/java/com/zzh/noteflow/gateway/config/RateLimiterConfig.java`
  - `noteflow-framework/noteflow-spring-boot-starter-biz-context/src/main/java/com/zzh/framework/biz/context/context/TraceIdContextHolder.java`
  - `noteflow-count/noteflow-count-api/src/main/java/com/zzh/noteflow/count/fallback/CountFeignApiFallback.java`
