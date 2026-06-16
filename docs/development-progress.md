# Omni 开发进度

更新时间：2026-06-17

本文档用于快速判断当前项目已经具备什么能力、哪些能力只是第一版可用、哪些还没有开始。更细的长期路线见 [roadmap.md](roadmap.md)。

## 当前结论

Omni 现在已经不是一次性 demo，而是一个具备 DDD 分层、显式会话、模型工具循环、MySQL 持久化、文件读取工具、Diff 审批和 Run 事件查询的 Web Agent 雏形。

它还不是完整 Codex：Shell 执行、流式输出、真实多工作区、身份权限、生产级部署和更完整的补丁能力还没有完成。

## 已完成

### 1. Agent 对话领域基础

状态：已完成第一版。

已具备：

- `Conversation` 聚合作为当前核心聚合根。
- 显式 `ConversationId`，没有隐藏 HTTP Session 或全局当前会话。
- `Message`、`MessageId`、`ToolCall` 等领域模型。
- 用户消息、assistant 消息、assistant tool calls、tool result 都进入真实消息历史。
- 自动标题：首条用户消息会生成默认会话标题。
- 会话级版本号，聚合变更会递增 `version`。
- 同一会话回合级串行化，避免并发回合互相覆盖。
- 模型失败时，已经写入聚合的用户消息会尽量持久化。

关键代码：

- [Conversation.java](/Users/yuntsy/My/Codex/Omni/src/main/java/dev/omni/agent/domain/model/Conversation.java)
- [ConversationApplicationService.java](/Users/yuntsy/My/Codex/Omni/src/main/java/dev/omni/agent/application/ConversationApplicationService.java)
- [InMemoryConversationLock.java](/Users/yuntsy/My/Codex/Omni/src/main/java/dev/omni/agent/infrastructure/concurrency/InMemoryConversationLock.java)

### 2. 模型调用与工具循环

状态：已完成第一版。

已具备：

- `LanguageModel` 端口隔离模型供应商协议。
- GLM OpenAI-compatible 适配器。
- `AgentEngine` 负责 Agent Loop 和最大循环次数保护。
- `ToolCatalog` 端口统一工具定义与执行。
- 工具不存在、参数错误、执行失败会转成模型可见的 tool result。
- 内置工具：
  - `echo`
  - `get_current_time`

关键代码：

- [AgentEngine.java](/Users/yuntsy/My/Codex/Omni/src/main/java/dev/omni/agent/application/AgentEngine.java)
- [LanguageModel.java](/Users/yuntsy/My/Codex/Omni/src/main/java/dev/omni/agent/application/port/out/LanguageModel.java)
- [GlmLanguageModel.java](/Users/yuntsy/My/Codex/Omni/src/main/java/dev/omni/agent/infrastructure/llm/GlmLanguageModel.java)
- [SpringToolCatalog.java](/Users/yuntsy/My/Codex/Omni/src/main/java/dev/omni/agent/infrastructure/tool/SpringToolCatalog.java)

### 3. 会话管理

状态：已完成第一版。

已具备：

- 创建会话。
- 获取会话聚合快照。
- 获取未归档会话列表。
- 手动更新会话标题。
- 归档会话。
- 清空消息，但不删除会话。
- 前端侧边栏显示会话列表。
- 前端可切换会话。
- 归档当前会话后，前端会切到下一个可用会话；没有可用会话时创建新会话。

已提供 API：

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/conversations` | 创建会话 |
| `GET` | `/api/conversations` | 获取未归档会话列表 |
| `GET` | `/api/conversations/{id}` | 获取会话聚合快照 |
| `PATCH` | `/api/conversations/{id}` | 修改标题 |
| `POST` | `/api/conversations/{id}/archive` | 归档会话 |
| `DELETE` | `/api/conversations/{id}/messages` | 清空消息 |

关键代码：

- [ConversationController.java](/Users/yuntsy/My/Codex/Omni/src/main/java/dev/omni/agent/api/rest/ConversationController.java)
- [OmniSidebar.vue](/Users/yuntsy/My/Codex/Omni/web/src/components/OmniSidebar.vue)
- [ChatWorkspace.vue](/Users/yuntsy/My/Codex/Omni/web/src/components/ChatWorkspace.vue)

### 4. MySQL 持久化地基

状态：已完成第一版，但数据库集成测试还没补齐。

已具备：

- Docker Compose MySQL 8 服务定义。
- `.env.example` 配置模板。
- Spring datasource 默认指向 MySQL。
- Flyway migration。
- MyBatis-Plus entity / mapper / repository adapter。
- `ConversationRepository.update` 继续使用 `id + version` 乐观更新语义。
- MyBatis 相关类只在 `infrastructure.persistence.mybatis`，没有进入领域层。
- `memory` profile 可用，用于不启动 MySQL 的本地/测试运行。

数据库表：

- `agent_conversations`
- `agent_messages`
- `agent_runs`
- `agent_run_events`
- `agent_approval_requests`

关键代码：

- [docker-compose.yml](/Users/yuntsy/My/Codex/Omni/docker-compose.yml)
- [V1__agent_core.sql](/Users/yuntsy/My/Codex/Omni/src/main/resources/db/migration/V1__agent_core.sql)
- [MyBatisConversationRepository.java](/Users/yuntsy/My/Codex/Omni/src/main/java/dev/omni/agent/infrastructure/persistence/mybatis/MyBatisConversationRepository.java)
- [application-memory.yml](/Users/yuntsy/My/Codex/Omni/src/main/resources/application-memory.yml)

### 5. Run/Event 运行记录

状态：已完成第一版查询视图。

已具备：

- 每次 `POST /api/conversations/{id}/turns` 创建一个 `AgentRun`。
- `ChatResponse` 返回：
  - `runId`
  - `status`
  - `approval`
- 记录关键事件：
  - user message appended
  - model request started/completed
  - tool call requested
  - tool result completed
  - approval requested/approved/rejected
  - patch applied
  - run completed/failed
- API 查询 run 和 run events。
- 前端 Inspector 有 Run 事件视图。

已提供 API：

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/runs/{runId}` | 获取 Run 状态 |
| `GET` | `/api/runs/{runId}/events` | 获取 Run 事件序列 |

关键代码：

- [AgentRun.java](/Users/yuntsy/My/Codex/Omni/src/main/java/dev/omni/agent/application/model/AgentRun.java)
- [RunController.java](/Users/yuntsy/My/Codex/Omni/src/main/java/dev/omni/agent/api/rest/RunController.java)
- [InspectorPanel.vue](/Users/yuntsy/My/Codex/Omni/web/src/components/InspectorPanel.vue)

### 6. 工作区文件工具与 Diff 审批

状态：已完成第一版。

已具备：

- 工作区根目录由 `OMNI_ROOT_DIR` 配置。
- 所有文件路径会 normalize，并拒绝越过工作区根目录。
- 文件工具：
  - `list_files`
  - `search_files`
  - `read_file`
  - `propose_file_patch`
- `search_files` 会跳过常见大目录：`.git`、`target`、`node_modules`、`dist` 等。
- `read_file` 支持行范围。
- `propose_file_patch` 不直接写文件，只创建审批请求。
- Agent Loop 遇到审批型工具会暂停并返回 `PENDING_APPROVAL`。
- Approve 后应用 unified diff，写入 tool result，并恢复 Agent Loop。
- Reject 后写入“用户拒绝修改”tool result，并恢复 Agent Loop。
- 前端展示 Diff 审批面板。

已提供 API：

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/approvals/{id}/approve` | 批准补丁并继续 Agent Loop |
| `POST` | `/api/approvals/{id}/reject` | 拒绝补丁并继续 Agent Loop |

关键代码：

- [WorkspacePathResolver.java](/Users/yuntsy/My/Codex/Omni/src/main/java/dev/omni/agent/infrastructure/workspace/WorkspacePathResolver.java)
- [WorkspaceFiles.java](/Users/yuntsy/My/Codex/Omni/src/main/java/dev/omni/agent/infrastructure/workspace/WorkspaceFiles.java)
- [UnifiedDiffPatchApplier.java](/Users/yuntsy/My/Codex/Omni/src/main/java/dev/omni/agent/infrastructure/workspace/UnifiedDiffPatchApplier.java)
- [ProposeFilePatchTool.java](/Users/yuntsy/My/Codex/Omni/src/main/java/dev/omni/agent/infrastructure/tool/workspace/ProposeFilePatchTool.java)
- [ApprovalApplicationService.java](/Users/yuntsy/My/Codex/Omni/src/main/java/dev/omni/agent/application/ApprovalApplicationService.java)

### 7. 前端 Web 工作台

状态：已完成第一版。

已具备：

- Vue 3 + Vite 前端。
- 左侧会话列表。
- 中间对话区。
- 右侧 Inspector。
- Runtime 配置展示。
- 消息历史展示。
- Tool calls 和 tool results 展示。
- Diff 审批 UI。
- Run events 视图。
- 基础 loading / empty / error / mobile 状态。

关键代码：

- [App.vue](/Users/yuntsy/My/Codex/Omni/web/src/App.vue)
- [ChatWorkspace.vue](/Users/yuntsy/My/Codex/Omni/web/src/components/ChatWorkspace.vue)
- [InspectorPanel.vue](/Users/yuntsy/My/Codex/Omni/web/src/components/InspectorPanel.vue)

### 8. 测试与验证

状态：已有基础测试，仍需补数据库集成测试和更多端到端测试。

当前测试覆盖：

- Conversation 标题、清空、归档、版本递增。
- 应用服务创建/加载/会话列表/失败持久化/并发串行。
- AgentEngine 工具循环。
- 审批型工具暂停。
- 内存会话仓储乐观锁。
- SpringToolCatalog 工具失败转 tool result。
- 工作区路径越界拒绝。
- unified diff 应用。
- `propose_file_patch` 只创建审批，不直接写文件。

测试文件：

- [ConversationTest.java](/Users/yuntsy/My/Codex/Omni/src/test/java/dev/omni/agent/domain/model/ConversationTest.java)
- [ConversationApplicationServiceTest.java](/Users/yuntsy/My/Codex/Omni/src/test/java/dev/omni/agent/application/ConversationApplicationServiceTest.java)
- [AgentEngineTest.java](/Users/yuntsy/My/Codex/Omni/src/test/java/dev/omni/agent/application/AgentEngineTest.java)
- [WorkspacePathResolverTest.java](/Users/yuntsy/My/Codex/Omni/src/test/java/dev/omni/agent/infrastructure/workspace/WorkspacePathResolverTest.java)
- [UnifiedDiffPatchApplierTest.java](/Users/yuntsy/My/Codex/Omni/src/test/java/dev/omni/agent/infrastructure/workspace/UnifiedDiffPatchApplierTest.java)
- [ProposeFilePatchToolTest.java](/Users/yuntsy/My/Codex/Omni/src/test/java/dev/omni/agent/infrastructure/tool/workspace/ProposeFilePatchToolTest.java)

最近一次验证结果：

- `mvn package` 通过。
- `cd web && npm run build` 通过。
- `docker compose config` 通过。
- `mvn spring-boot:run -Dspring-boot.run.profiles=memory` 可启动。
- `docker compose up -d mysql` 因本机 Docker daemon 未运行，未完成容器启动验证。

## 部分完成，还需要增强

### 1. MySQL 集成测试

当前状态：

- MySQL/Flyway/MyBatis-Plus 代码和 migration 已完成。
- Docker Compose 配置语法已验证。
- 因 Docker daemon 未运行，尚未实际启动 MySQL 做集成验证。

待完成：

- 使用 Testcontainers 或本地 Docker Compose 跑数据库集成测试。
- 给 MyBatis 版 `ConversationRepository` 补仓储契约测试。
- 验证 Flyway migration 能在空库上启动。
- 验证消息顺序、toolCalls JSON、toolError 能完整恢复。
- 验证 `id + version` 能拒绝陈旧聚合更新。

### 2. Diff Patch 能力

当前状态：

- 已支持基础 unified diff hunk 应用。
- 已有单文件补丁测试。

待完成：

- 更完整支持新建文件、删除文件、多 hunk、更复杂上下文。
- 对 patch 格式做更友好的错误提示。
- 审批 UI 做更好的 diff 高亮。
- 对超大 patch 增加限制和分页。

### 3. Run/Event 可观测性

当前状态：

- 已能持久化和查询事件。
- 前端 Inspector 能展示事件列表。

待完成：

- SSE 或 WebSocket 流式事件。
- token 统计。
- 模型耗时、工具耗时。
- 每个工具调用的结构化输入/输出摘要。
- failed run 的恢复或重试策略。

### 4. 前端产品体验

当前状态：

- Web 工作台可用。
- 核心状态已经接真实后端。

待完成：

- 会话重命名目前使用浏览器 prompt，后续应改为内联编辑或弹窗。
- 审批区需要更好的 diff 视觉设计。
- 移动端和小屏布局还需要系统验收。
- stale conversation、网络断开、审批过期等状态需要更细。

## 未完成

### 1. Shell 执行

状态：未开始。

计划能力：

- 工具 `propose_shell_command`。
- 命令必须审批。
- Approve 后执行命令。
- 记录 stdout、stderr、exitCode、duration、timeout。
- 命令默认在 `OMNI_ROOT_DIR` 下执行。
- 必须有 timeout，超时后清理进程。
- Shell 权限策略抽象为 `CommandPolicy`，不要混入 `Conversation` 聚合。

建议优先级：P1，下一阶段重点。

### 2. 流式输出

状态：未开始。

计划能力：

- 模型回复流式展示。
- 工具调用事件实时进入 Inspector。
- 审批请求实时出现。
- Run events 通过 SSE 或 WebSocket 推送。

建议优先级：P1。

### 3. 多工作区

状态：未开始。

当前限制：

- 第一版只支持服务端配置的单个 `OMNI_ROOT_DIR`。

计划能力：

- Workspace 聚合或独立限界上下文。
- 每个会话绑定工作区。
- 工作区配置、状态、权限和文件根目录独立管理。

建议优先级：P2。

### 4. 身份、权限和多租户

状态：未开始。

计划能力：

- 用户身份。
- 对话所有权。
- 工作区成员关系。
- API 授权。
- 审批人记录。

建议优先级：P2，产品要多人使用前必须完成。

### 5. 生产部署能力

状态：未开始。

计划能力：

- 生产 profile。
- 健康检查完善。
- 日志结构化。
- 配置校验。
- 数据库 migration 发布流程。
- 密钥管理。

建议优先级：P2。

### 6. 更完整的 Agent 能力

状态：未开始或仅有雏形。

计划能力：

- 任务计划/步骤状态。
- 多轮长任务恢复。
- 文件变更摘要。
- 自动测试建议。
- 模型上下文裁剪。
- 工具结果压缩。
- Agent 自身错误恢复。

建议优先级：P1/P2，取决于 Shell 执行完成后的产品方向。

## 当前推荐下一步

### Step 1：补数据库集成验证

原因：

MySQL 是默认正式持久化目标，但当前还缺少真实数据库启动验证和仓储契约测试。这个地基要先打牢，否则后面 Shell、文件变更历史、用户系统都会压在不稳的存储层上。

建议任务：

- 启动 Docker daemon。
- 执行 `docker compose up -d mysql`。
- 跑一次 `mvn spring-boot:run` 验证 Flyway migration。
- 增加 MyBatis `ConversationRepository` 集成测试。
- 增加 optimistic version stale update 测试。

### Step 2：实现 Shell 审批执行

原因：

Codex-like Agent 的下一个关键能力是执行命令，但必须继续坚持“审批后执行”。

建议任务：

- 新增 `CommandPolicy`。
- 新增 `ShellCommandExecutor` 端口。
- 新增 `propose_shell_command` 工具。
- 扩展 `ApprovalRequest` 支持 `FILE_PATCH` / `SHELL_COMMAND` 类型。
- Approve 后执行命令并写入 tool result。
- Run events 记录 command started/completed/failed。

### Step 3：优化审批和 Run 前端体验

原因：

现在功能通了，但产品感还比较初级。审批 UI、事件流和错误态会直接影响用户信任。

建议任务：

- Diff 高亮。
- 审批弹层改为更明确的 review panel。
- Run events 支持刷新或实时更新。
- 失败状态展示可恢复动作。

## 不要做的事

- 不要把 MyBatis entity 放入 domain 或 API response。
- 不要恢复隐藏全局会话状态。
- 不要新增直接写文件工具绕过审批。
- 不要把 Shell 权限策略写进 `Conversation` 聚合。
- 不要删除 `docs` 目录下的文件，除非明确要求删除某个文件。

