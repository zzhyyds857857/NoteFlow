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
        ├── ProfileView.vue      # 个人/他人主页头卡统计 + 已发布笔记游标分页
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
# 类型检查与生产构建
npx vue-tsc --noEmit
npm run build
```

---

## 四、端到端实测归档（2026-12-26）

### 1. 测试环境
- 前端：`noteflow-web`（Vite `127.0.0.1:5173`）
- 后端：全量 11 个微服务（`gateway:8000`、`auth:8081`、`oss:8082`、`user:8083`、`kv:8084`、`idgen:8085`、`note:8086`、`relation:8087`、`count:8088`、`search:8090`、`comment:8091`），全部注册于 Nacos `noteflow` 命名空间
- 中间件：MySQL 8、Redis（RedisBloom）、Nacos、RocketMQ、Cassandra、ZooKeeper、Elasticsearch 7（IK 分词）、MinIO、Canal 全部在线运行

### 2. 实测验证结果汇总

| 业务链路 | 实测结果 | 关键核验点 |
|---|---|---|
| 游客发现流与多维筛选 | **通过** | `POST /search/search/note` 空关键词 `match_all`、图文/视频筛选、综合/最新排序切换均 HTTP `200` |
| 笔记与创作者搜索高亮 | **通过** | ES 关键词 `<mark>` 安全分词高亮正常；用户搜索 `POST /search/search/user` 正常 |
| 游客鉴权守卫与验证码登录 | **通过** | 未登录点赞拦截唤起 `AuthModal`；`POST /auth/verification/code/send` 与 `/auth/login` 闭环通过；退出登录 `/auth/logout` 正常 |
| 笔记详情双栏弹窗（含窄屏适配） | **通过** | 宽屏（`1280x900`）双栏与窄屏（`1016x953`）纵排均完整展示无底部裁切；19 位雪花 ID 完整透传 |
| 点赞 / 取消点赞 & 收藏 / 取消收藏 | **通过** | 乐观更新即时切换陶土橘/蜂蜜金态，单次点击严格发出 1 次请求，无重复提交 |
| 二级评论展开、发布与删除 | **部分通过** | 展开子评论 `comment/child/list`、发布 `comment/publish`、删除 `comment/delete` 均 HTTP `200`（见下方后端边界 #4） |
| MinIO 文件上传与图文发布 | **通过** | `POST /oss/file/upload` 返回 MinIO URL 并预览；`POST /note/note/publish` 发布成功并在个人页展示 |
| 笔记作者管理（置顶/私密/编辑回填） | **部分通过** | 置顶 `/note/top`、设为私密 `/note/visible/onlyme`、`/publish?edit=<id>` 回填均通过（见下方后端边界 #3/#5） |
| 个人主页游标分页与资料编辑 | **通过** | `/note/published/list` 游标分页加载通过；`/user/update` 修改个人简介并还原通过（兼容 5 位旧 `noteflowId`） |
| 关注 / 粉丝列表分页 | **部分通过** | `/relation/following/list` 与 `/relation/fans/list` 分页渲染正常（见下方后端边界 #2） |

### 3. 实测定位并已修复的前端缺陷
1. **`authStore.requireLogin` 递归死循环**：已登录态错误调用 `onAfterLogin` 回调引发栈溢出与并发请求，已修正为“已登录直接返回 `true`，仅未登录暂存回调”。
2. **`EditProfileModal` 误校验未修改字段**：历史 5 位 `noteflowId` 账号修改简介时被前端 6–15 位规则阻断，已改为仅校验并提交变更字段。
3. **`NoteDetailModal` 窄屏底部裁切**：`< 1024px` 视口下改用 `flex-col h-[90vh]` + `flex-1 min-h-0` 布局，复测 `1016x953` 底部操作栏完整可见。
4. **关注状态容错与异常静默**：遇 `RELATION-20004`（已关注）自动同步为已关注态；已由全局拦截器 Toast 提示的业务异常在调用处妥善捕获，避免控制台出现未捕获 Promise。

### 4. 联调暴露的后端现状与后续修复建议（本次按约定未改后端）
1. **`UserServiceImpl.findUserProfile`（`noteflow-user-biz`）**：DB 回源分支未 select `UserDO::getId` 与 `UserDO::getBirthday`，返回 `userId` 可能为 `null`（前端已在 `authStore` 通过 `noteflowId` 搜索反查兜底，实测成功解析 `userId=104`）。
2. **`RelationServiceImpl.findFollowingList`（`noteflow-user-relation-biz` L334）**：Redis 缓存命中分支误写 `.userId(userId)` 而非 `.userId(findUserByIdRspVO.getId())`，导致关注列表所有条目均返回查询者本人 `userId`。
3. **`NoteServiceImpl.updateNote`（`noteflow-note-biz`）**：更新笔记时即使未传 `topicId` 也触发话题存在校验并报 `NOTE-20005`（而 `publishNote` 允许 `topicId` 为空）。
4. **`CommentServiceImpl.findCommentPageList`（`noteflow-comment-biz`）**：新评论入库后 `totalCount` 递增，但一级评论分页列表缓存未即时包含新写入评论，需待缓存失效或刷新后显现。
5. **`NoteServiceImpl.findPublishedNoteList`（`noteflow-note-biz`）**：作者本人查看自己主页时，设为“仅自己可见”的私密笔记未在游标列表中返回，导致无法从主页再次进入管理私密笔记。
