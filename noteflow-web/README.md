# NoteFlow Web (`noteflow-web`)

NoteFlow 社区平台的配套 Web 客户端，基于 **Vue 3 + TypeScript + Vite 6 + Pinia + Vue Router 4 + Tailwind CSS v4 + Axios + json-bigint** 构建，通过 Vite 本地代理（`/api -> noteflow-gateway:8000`）与后端 11 个微服务完成全链路对接。

---

## 一、设计语言：奶油黑咖（Warm Neutrals / Espresso）

- **暖中性色基底**：暖纸白画布 `#FDFCFA`、燕麦米柔底 `#F4F0EA`、暖炭墨主字 `#231F1D`、焙豆灰次字 `#635C56`、暖黑咖主按钮 `#2C2623`。
- **去边框“透明画框”**：瀑布流卡片去除硬外框与厚重阴影，用 `16px` 圆角画框突出用户摄影与图文内容。
- **有机大圆角与胶囊语言**：弹窗与容器采用 `24px–28px` 圆角，导航项、筛选标签与按钮采用全圆角胶囊设计。
- **克制的微交互点缀**：全站大面积去色化，仅在点赞（陶土橘 `#D96B43`）与收藏（蜂蜜金 `#C68E28`）提供局部暖色反馈。

---

## 二、工程结构与核心亮点

```text
noteflow-web/
├── .env.example                 # 网关代理与 API 前缀示例配置
├── vite.config.ts               # 读取 VITE_GATEWAY_TARGET（默认 http://127.0.0.1:8000）
└── src/
    ├── style.css                # 奶油黑咖 CSS 变量令牌与瀑布流样式
    ├── types/                   # 后端 VO/DTO 严格映射（全部 ID/cursor 为 string）
    ├── utils/
    │   ├── request.ts           # json-bigint 解析 + Bearer 透传 + 401/429 统一拦截
    │   ├── highlight.ts         # ES <strong> 安全分词渲染器（禁用裸 v-html）
    │   └── format.ts            # ID 归一化、时间/计数调整、ParamUtils 表单预校验
    ├── api/                     # auth / search / note / comment / user / relation / oss
    ├── stores/                  # auth（持久化 + 登录弹窗守卫）/ noteModal / toast
    ├── layouts/AppShell.vue     # 左侧精简胶囊导航 + 顶栏搜索 + 移动端底栏 + 全局弹窗
    ├── components/
    │   ├── auth/AuthModal.vue           # 验证码 / 密码双模式登录弹窗
    │   ├── note/NoteCard.vue            # 无边框透明画框瀑布流卡片
    │   ├── note/NoteDetailModal.vue     # 双栏分屏详情（轮播/视频/作者管理/乐观互动）
    │   ├── note/CommentSection.vue      # 一级评论分页 + COMMENT_NOT_FOUND 空态降级
    │   ├── note/CommentItem.vue         # 二级回复展开分页 + 评论点赞乐观更新/删除
    │   └── profile/EditProfileModal.vue # 增量校验资料编辑（头像/背景图）+ 修改密码
    └── views/
        ├── DiscoverView.vue     # 空关键词发现流 + 笔记/创作者搜索 + 类型/排序/时间筛选
        ├── PublishView.vue      # 图文（1–8 张）/ 视频上传发布与 ?edit=<noteId> 编辑复用
        ├── ProfileView.vue      # 个人/他人主页头卡统计 + 笔记/收藏/赞过三 Tab 游标分页
        └── RelationView.vue     # 关注列表 / 粉丝列表双 Tab 分页管理
```

### 4 项关键工程实现
1. **19 位雪花 ID 零精度丢失**：`Axios` `transformResponse` 使用 `json-bigint({ storeAsString: true })` 解析响应体，杜绝 JS `Number` 精度截断。
2. **网关鉴权与限流联动**：拦截器自动注入 `Authorization: Bearer <token>`；401 清理失效态并唤起 `AuthModal`；429 解析网关 JSON 并触发 3.5s 冷却退避 Toast。
3. **乐观更新 + 防连点锁**：笔记点赞/收藏与评论点赞均加请求中锁，点击立即反馈并支持失败回滚。
4. **安全高亮与增量资料校验**：ES 高亮词走纯分词 `<mark>` 渲染避免 XSS；资料编辑仅对实际修改过的字段执行格式校验并提交，兼容历史短 `noteflowId` 账号。

---

## 三、本地开发与构建

> 环境要求：Node.js 20+（已验证 `v22.23.2` / `npm 10.9.8`）。

```bash
cd noteflow-web
cp .env.example .env.local   # 可选：按需修改 VITE_GATEWAY_TARGET
npm install
npm run dev                  # http://127.0.0.1:5173
```

```bash
# Vitest 核心工具单元测试（highlight / format / request）、类型检查与生产构建
npm run test
npx vue-tsc --noEmit
npm run build
```

---

## 四、端到端实测归档（2026-12-26 初测 / 2026-12-27 复测闭环）

### 1. 测试环境
- 前端：`noteflow-web`（Vite `127.0.0.1:5173`）
- 后端：全量 11 个微服务（`gateway:8000`、`auth:8081`、`oss:8082`、`user:8083`、`kv:8084`、`idgen:8085`、`note:8086`、`relation:8087`、`count:8088`、`search:8090`、`comment:8091`），全部注册于 Nacos `noteflow` 命名空间
- 中间件：MySQL 8、Redis（RedisBloom）、Nacos、RocketMQ、Cassandra、ZooKeeper、Elasticsearch 7（IK 分词）、MinIO、Canal 全部在线运行

### 2. 实测验证结果汇总

| 业务链路 | 实测结果 | 关键核验点 |
|---|---|---|
| 游客发现流与多维筛选 | **通过** | `POST /search/search/note` 空关键词 `match_all`、图文/视频筛选、综合/最新排序切换均 HTTP `200` |
| 笔记与创作者搜索高亮 | **通过** | ES 关键词 `<mark>` 安全分词高亮正常；用户搜索 `POST /search/search/user` 正常 |
| 游客鉴权守卫与验证码登录/注册 | **通过** | 未登录点赞拦截唤起 `AuthModal`；`/auth/verification/code/send`、`/auth/login`（含新号 Leaf 发号注册）、`/auth/logout` 全闭环通过 |
| 笔记详情双栏弹窗（含窄屏适配） | **通过** | 宽屏（`1280x900`）双栏与窄屏（`1016x953`）纵排均完整展示无底部裁切；19 位雪花 ID 完整透传 |
| 点赞 / 取消点赞 & 收藏 / 取消收藏 | **通过** | 乐观更新即时切换陶土橘/蜂蜜金态，单次点击严格发出 1 次请求，无重复提交 |
| 一级/二级评论发布、分页与删除 | **通过（已复测闭环）** | 2026-12-27 修复一级评论本地缓存空串污染、下标错位与分页切片后，新发评论即时可见且 `pageNo=2` 切片正确 |
| MinIO 文件上传与图文发布 | **通过** | `POST /oss/file/upload` 返回 MinIO URL 并预览；`POST /note/note/publish` 发布成功并在个人页展示 |
| 笔记作者管理（置顶/私密双向切换/无话题编辑） | **通过（已复测闭环）** | 2026-12-27 补齐 `POST /note/visible/public` 与发布/编辑页可选 `visible`，支持详情菜单与编辑页公开/仅自己可见双向切换并无刷新实时同步主页 `私密` 角标；编辑页新增顶部返回胶囊与未保存修改确认弹窗 |
| 个人主页三 Tab 游标分页与资料编辑 | **通过（已复测闭环）** | `/user/profile` DB 回源 `userId`/`age` 与脏缓存自愈通过；2026-12-28 补齐小红书风格居中胶囊「笔记 / 收藏 / 赞过」三 Tab（`/note/published/list`、`/note/collected/list`、`/note/liked/list`）游标分页、详情取消收藏/赞过实时同步与他人视角私密过滤 |
| 关注 / 粉丝列表分页与计数 | **通过（已复测闭环）** | 2026-12-27 修复关注列表缓存命中 `userId` 错乱，并经 `/count/users/data` 批量补齐粉丝列表 `noteTotal`/`fansTotal` |

### 3. 实测定位并已修复的前端缺陷
1. **`authStore.requireLogin` 递归死循环**：已登录态错误调用 `onAfterLogin` 回调引发栈溢出与并发请求，已修正为“已登录直接返回 `true`，仅未登录暂存回调”。
2. **`EditProfileModal` 误校验未修改字段**：历史 5 位 `noteflowId` 账号修改简介时被前端 6–15 位规则阻断，已改为仅校验并提交变更字段。
3. **`NoteDetailModal` 窄屏底部裁切**：`< 1024px` 视口下改用 `flex-col h-[90vh]` + `flex-1 min-h-0` 布局，复测 `1016x953` 底部操作栏完整可见。
4. **关注状态容错与异常静默**：遇 `RELATION-20004`（已关注）自动同步为已关注态；已由全局拦截器 Toast 提示的业务异常在调用处妥善捕获，避免控制台出现未捕获 Promise。
5. **小红书风格视觉与交互精修（2026-12-27 / 2026-12-28）**：全站清除全部下划线改为柔和变深/浅底反馈；发现页用统一圆角「筛选」分组浮层替换浏览器原生 `<select>`；重构关注/粉丝页与创作/编辑页顶部返回胶囊；优化全站字号/字重层级（导航 `16px`、详情标题 `18px`/正文 `15px`、评论区 `36px` 头像顶部齐平对齐 + 常规浅灰昵称 + `14px` 深墨正文与短横线展开回复）；个人主页升级为小红书居中胶囊「笔记 / 收藏 / 赞过」三 Tab 游标分页闭环，并接入 Vitest 核心单测与 GitHub Actions CI。

### 4. 联调暴露的后端边界与修复闭环归档（均已于 `442e1e7` / `65e9d6a` 修复并复测）
1. **`UserServiceImpl.findUserProfile`（`noteflow-user-biz`）**：✅ 已在 DB 回源补全 `id`/`birthday` 查询，并在本地/Redis 缓存命中时对历史缺 `userId` 脏缓存自动穿透自愈。
2. **`RelationServiceImpl.findFollowingList` & `findFansList`（`noteflow-user-relation-biz`）**：✅ 已修正关注列表缓存命中分支误填查询者 `userId`；新增 `POST /count/users/data` 批量补齐粉丝列表 `noteTotal`/`fansTotal`。
3. **`NoteServiceImpl.updateNote`（`noteflow-note-biz`）**：✅ 已修正未传 `topicId` 误报 `NOTE-20005`、无正文改有正文未回写 `contentUuid`、以及无正文笔记重复保存触发 `deleteNoteContent(null)` 的边界问题。
4. **`CommentServiceImpl.findCommentPageList`（`noteflow-comment-biz`）**：✅ 已修复本地缓存 `getAll` 写入空串污染、MGET 未命中取错集合下标、ZSet 漏传分页 `offset/pageSize` 及 `update_hot_comments.lua` 数值比较问题。
5. **`NoteServiceImpl.findPublishedNoteList` & `visibleOnlyMe`（`noteflow-note-biz`）**：✅ 作者本人直查 DB 可见私密笔记且绝不读写共享公开缓存；`visibleOnlyMe` 同步清理公开列表缓存并延时双删。
6. **工程基建与回归验证**：✅ 已补齐 `sql/leaf_schema.sql`（修复新号注册 Leaf 键名）、`noteflow-kv-biz` 可执行 JAR 打包插件、GitHub Actions CI（`.github/workflows/ci.yml`）及可复用接口冒烟脚本（[`scripts/e2e/smoke_test.py`](../scripts/e2e/smoke_test.py)）。
