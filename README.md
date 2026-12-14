# NoteFlow

面向内容创作者与社区用户的内容分享平台，支持图文/视频笔记发布、点赞收藏、评论互动、用户关注与内容搜索。核心业务按微服务拆分，重点解决高并发读写场景下的热点查询、高频点赞与计数一致性问题。

## 技术栈

| 类别 | 选型 |
|---|---|
| 基础框架 | Java 17、Spring Boot 3、Spring Cloud Alibaba（Nacos 注册/配置中心） |
| 存储 | MySQL、MyBatis-Plus、Redis、Cassandra（笔记/评论文本）、Elasticsearch（搜索） |
| 消息与调度 | RocketMQ（顺序消息 / 异步解耦）、XXL-JOB（分片对账任务） |
| 缓存 | Caffeine（本地一级）+ Redis（分布式二级） |
| 数据同步 | Canal（MySQL binlog 增量同步到 ES） |
| 其他 | Sa-Token（鉴权）、MinIO / 对象存储、Guava RateLimiter、BufferTrigger |

## 模块划分

| 模块 | 端口 | 职责 |
|---|---|---|
| `noteflow-gateway` | 8000 | 网关：路由、鉴权、限流 |
| `noteflow-auth` | 8081 | 认证：登录、注册、账号注销 |
| `noteflow-oss` | 8082 | 对象存储：图片/视频上传凭证 |
| `noteflow-user` | 8083 | 用户：资料、关注/粉丝、用户计数 |
| `noteflow-kv` | 8084 | 笔记/评论文本存储（Cassandra） |
| `noteflow-distributed-id-generator` | 8085 | 分布式 ID（Leaf 号段模式） |
| `noteflow-note` | 8086 | 笔记：发布、详情、点赞、收藏、评论数 |
| `noteflow-user-relation` | 8087 | 关注关系：关注、取关、关注列表 |
| `noteflow-count` | 8088 | 计数聚合：点赞/收藏/评论/粉丝数 |
| `noteflow-data-align` | 8089 | 数据对账：按日重算计数 |
| `noteflow-search` | 8090 | 搜索：ES 索引、Canal 增量同步 |
| `noteflow-comment` | 8091 | 评论：发表、二级评论、评论点赞 |
| `noteflow-framework` | - | 公共组件：上下文、日志、Jackson、工具类 |

## 核心链路与设计

### 1. 热点笔记查询：两级缓存 + 并行查询

- **Caffeine + Redis 两级缓存**：本地缓存挡住绝大部分重复读，Redis 作为跨实例共享层；缓存 TTL 加随机抖动避免同一时刻批量失效；笔记更新通过延迟删除消息清理缓存。
- **并行查询**：笔记详情需要聚合「笔记主体（MySQL）」「正文（Cassandra）」「作者信息（用户服务）」三份数据，用 `CompletableFuture` 并行调用，串行链路改为取最慢一步。

| 场景（200 QPS 恒定压测） | 直查 DB | 仅 Redis | 两级缓存 |
|---|---|---|---|
| 平均 RT | 7.9 ms | 1.5 ms | **0.7 ms** |
| P95 | 9 ms | 2 ms | **1 ms** |
| 吞吐上限 | 231 /s | 10,385 /s | **15,431 /s** |

> 关闭缓存场景下，并行查询使平均响应时间从 9.6 ms 降到 **5.9 ms（-38.5%）**。

### 2. 高频点赞：Bloom + ZSet + MQ 异步落库

```
点赞请求 → Bloom 过滤器（快速判重，O(1) 无读库）
         → ZSet（记录用户点赞列表，支持取消与列表查询）
         → 未命中再回源 MySQL 校验
         → 写 Redis 后发送 RocketMQ 顺序消息（按 userId 分区）→ 立即返回
                                          ↓
                              消费者：内存合并 + 批量 upsert
```

- **顺序消息**：以 `userId` 为分区键，保证同一用户点赞/取消的顺序；消费端按批合并同用户同笔记的重复操作。
- **消费限流**：Guava RateLimiter 按消息数申请令牌（可热更新阈值），避免突发流量直接打穿数据库。
- **批量写库与死锁消除**：批量 `INSERT ... ON DUPLICATE KEY UPDATE` 前按联合唯一键 `(user_id, note_id)` 排序，消除多线程交叉加锁。

| 指标 | 同步写库 | 异步（MQ 落库） |
|---|---|---|
| 接口平均 RT | 11.7 ms | **6.5 ms（-44%）** |
| 接口 P95 | 20 ms | **11 ms** |

> 压测中批量 upsert 的唯一索引交叉加锁共触发 **55 次死锁**，按 `(user_id, note_id)` 排序后降为 **0 次**；消费端 `pullInterval` 从 1000ms 调到 0 后，消费能力由 12.8 条/秒提升至 320+ 条/秒。

### 3. 互动计数聚合与对账

- **BufferTrigger 聚合**：点赞、收藏、评论、粉丝数变更先进入缓冲区，按「最多 1000 条」或「约 1 秒」聚合为一次变更，更新 Redis 后再批量落库，把 N 次写合并为 1 次。
- **XXL-JOB 分片对账**：按日重算「当日有变更的笔记/用户」计数，用 `XxlJobHelper.getShardIndex/getShardTotal` 分片并行处理，校正计数偏差。

### 4. 评论异步写入与补偿

- 评论通过 RocketMQ 异步批量落库，降低同步写库对接口 RT 的影响。
- 消息发送失败时：Spring Retry 自动重试 → 仍失败则写入失败消息表 `t_mq_send_fail` 持久化 → Spring 定时任务（每 60 秒）扫描补发，降低消息丢失风险。

### 5. 搜索

- Elasticsearch 承载笔记/用户搜索，Canal 监听 MySQL binlog 做增量同步（`noteflow-search` 中的 `CanalClient`）。

## 压测与验证

压测脚本、原始数据与报告都在 `perf/` 目录：

| 想了解 | 打开 |
|---|---|
| 全部报告索引（25 份 JMeter 报告） | `perf/reports/index.html` |
| 缓存 / 并行实验报告 | `perf/docs/01-cache-and-parallel.md` |
| 点赞链路实验报告 | `perf/docs/02-like.md` |
| 压测脚本（JMX） | `perf/scripts/` |
| 造数与工具 | `perf/assets/` |

**实验结论摘要**

- **Bloom vs Roaring**：改用 Roaring Bitmap 反而更慢（平均 RT 11.7→15.0 ms、P95 20→28 ms），因为以 19 位雪花 noteId 作位偏移会使容器稀疏化，最终保留 Bloom。
- **同步 vs 异步**：异步落库使接口平均 RT 降低 44%、P95 降低 45%；代价是落库有毫秒到秒级延迟，由 MQ 削峰。
- **消费能力**：瓶颈在拉取间隔而非限流参数；`pull-interval=1000ms` 时 12.8 条/秒，设为 0 后 320+ 条/秒。
- **幂等与顺序**：同一用户重复点赞、同一条消息重复消费均只落 1 行；快速点赞/取消交替的终态与最后一次操作一致。

## 本地运行

### 依赖中间件

| 组件 | 默认地址 | 说明 |
|---|---|---|
| MySQL | `127.0.0.1:3307` | 库名 `noteflow` |
| Redis | `127.0.0.1:6379` | 需支持 RedisBloom（`BF.*`）模块 |
| RocketMQ | `127.0.0.1:9876` | NameServer |
| Nacos | `127.0.0.1:8848` | 命名空间 `noteflow` |
| Cassandra | `127.0.0.1:9042` | keyspace `noteflow` |
| Elasticsearch | `127.0.0.1:9200` | 搜索模块使用 |
| MinIO / OSS | - | 图片存储 |
| XXL-JOB | - | 数据对账调度 |

### 启动步骤

1. 初始化各中间件，导入数据库表结构；Nacos 中创建命名空间 `noteflow` 并按需发布配置（如 `noteflow-note-dev.yaml` 的限流参数）。
2. 各服务的本地配置位于 `src/main/resources/config/application-dev.yml`（含数据库口令，不随仓库提交），可从 `application.yml` 的默认值复制模板后填写。
3. 编译：`mvn clean install -DskipTests`
4. 按依赖顺序启动：`user` → `kv` → `note` → `count` → `comment` → `user-relation` → `search` → `oss` → `auth` → `gateway`（`data-align`、`distributed-id-generator` 按需启动）。

### 可调参数（`application.yml`，可在 `application-dev.yml` 覆盖）

```yaml
noteflow:
  note:
    cache-mode: level2         # none | redis | level2
    parallel: true             # 详情接口是否并行调用下游
    like-check: bloom          # bloom | bitmap
    like-mode: async           # async | sync（sync 仅压测对照用）
    consumer:
      rate-limit: 5000         # 每秒令牌数，支持 Nacos 动态调整
      rate-limit-mode: per-message
      batch-size: 30
      pull-interval: 0
```

## 目录结构

```
noteflow/
├── noteflow-gateway/            # 网关
├── noteflow-framework/          # 公共组件（common / 上下文 / 操作日志 / Jackson）
├── noteflow-note/               # 笔记（核心：详情缓存、点赞、收藏、评论数）
├── noteflow-user/               # 用户
├── noteflow-kv/                 # Cassandra 文本存储
├── noteflow-count/              # 计数聚合（BufferTrigger）
├── noteflow-comment/            # 评论（异步写入 + 重试补偿）
├── noteflow-search/             # ES 搜索 + Canal 同步
├── noteflow-data-align/         # XXL-JOB 计数对账
├── noteflow-user-relation/      # 关注关系
├── noteflow-oss/                # 对象存储
├── noteflow-auth/               # 认证
├── noteflow-distributed-id-generator/  # 分布式 ID
├── perf/                        # 压测脚本、报告与证据
└── pom.xml
```
