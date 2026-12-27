# NoteFlow 接口端到端冒烟测试 (`scripts/e2e`)

面向已启动的 NoteFlow 微服务集群（经网关 `noteflow-gateway:8000`），验证核心业务与历史回归边界。脚本仅依赖 Python 3.10+ 标准库，无需 `pip install`，跨平台运行。

## 覆盖检查项

1. **验证码登录**：调用 `/auth/verification/code/send` + 读取 Redis 验证码 + `/auth/login` 获取 Bearer Token。
2. **用户主页回源与脏缓存自愈**：验证 `/user/user/profile` DB 回源正确返回 `userId` 与基于 `birthday` 计算的 `age`，并验证缺失 `userId` 的历史脏缓存可自动穿透自愈。
3. **关注列表缓存命中 & 粉丝列表计数回填**：验证 `/relation/relation/following/list` Redis ZSet 命中时返回被关注者自身 `userId`；验证 `/relation/relation/fans/list` 经 `/count/users/data` 批量回填 `noteTotal` / `fansTotal`。
4. **笔记更新边界**：验证无正文 → 无正文（避免空 UUID 删除异常）、无正文 → 有正文且不传 `topicId`（自动生成并持久化 `contentUuid`）、非法 `topicId` 返回 `NOTE-20005`。
5. **一级评论即时可见与分页切片**：预热旧评论进本地缓存 + ZSet 后发送新一级评论，连续刷新 2 次验证新评论立即可见且不污染本地缓存，`pageNo=2` 切片正确返回空列表。
6. **私密笔记可见性与缓存隔离**：设为仅自己可见后，作者主页立即可见，访客主页立即不可见且作者反复查询不会将私密笔记写入共享缓存。
7. **新用户注册闭环（可选）**：传入 `--register-phone` 验证 Leaf 号段（`leaf-segment-noteflow-id` / `leaf-segment-user-id`）全链路发号与自动建号。

## 使用方法

所有地址、密码与测试手机号均通过 CLI 参数或环境变量传入（脚本内不含任何硬编码凭据）：

```bash
# 方式 1：命令行参数
python scripts/e2e/smoke_test.py \
  --gateway http://127.0.0.1:8000 \
  --redis-host 127.0.0.1 \
  --redis-port 6379 \
  --redis-password "<YOUR_REDIS_PASSWORD>" \
  --phone-a "<AUTHOR_PHONE>" \
  --phone-b "<VISITOR_PHONE>" \
  --register-phone "<OPTIONAL_NEW_USER_PHONE>"
```

```bash
# 方式 2：环境变量（Bash / PowerShell 均可）
export NOTEFLOW_GATEWAY_URL=http://127.0.0.1:8000
export NOTEFLOW_REDIS_HOST=127.0.0.1
export NOTEFLOW_REDIS_PORT=6379
export NOTEFLOW_REDIS_PASSWORD="<YOUR_REDIS_PASSWORD>"
export NOTEFLOW_TEST_PHONE_A="<AUTHOR_PHONE>"
export NOTEFLOW_TEST_PHONE_B="<VISITOR_PHONE>"
python scripts/e2e/smoke_test.py
```

脚本执行完毕后会自动清理本次创建的临时笔记、评论、新增关注与登录态。
