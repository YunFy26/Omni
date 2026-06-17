# Omni 项目学习手册

版本：1.0
适用对象：具备 Java、HTTP、数据库、前端基础的计算机专业学生
源码范围：当前仓库 `main` 工作区

## 目录

1. 项目定位
2. 技术栈与工程结构
3. 本地运行
4. 构建与验证
5. 后端分层设计
6. 一次对话请求的完整执行流程
7. 领域模型
8. 应用层编排
9. 模型适配层
10. 工具系统
11. 文件补丁审批机制
12. 持久化设计
13. 并发控制与一致性
14. HTTP API
15. 前端工作台
16. 测试体系
17. 常见开发任务
18. 学习路线

## 1. 项目定位

Omni 是一个基于 Java 实现的 Coding Agent。项目目标不是只演示一次模型调用，而是把 Agent 产品中的关键机制拆分为可学习、可测试、可扩展的工程模块。

当前版本已经实现以下能力：

- 显式会话身份 `ConversationId`
- 对话聚合与消息历史管理
- 模型调用端口 `LanguageModel`
- GLM OpenAI-compatible 协议适配
- 多轮工具调用循环
- Spring Bean 自动注册工具
- 工作区文件读取与搜索工具
- 文件补丁审批工具 `propose_file_patch`
- MySQL 8、Flyway、MyBatis-Plus 持久化
- 会话级锁与聚合版本校验
- Agent Run 与 Run Event 运行记录
- Vue 3 Agent Console

项目核心关注点是 Agent 运行机制、DDD 分层、端口适配器、持久化一致性和前后端可观测性。

## 2. 技术栈与工程结构

### 2.1 技术栈

| 模块 | 技术 |
| --- | --- |
| 后端语言 | Java 17 |
| 后端框架 | Spring Boot 3.5 |
| 构建工具 | Maven |
| HTTP 层 | Spring MVC |
| 配置绑定 | Spring Boot Configuration Properties |
| 模型供应商 | GLM OpenAI-compatible API |
| 数据库 | MySQL 8 |
| 数据库迁移 | Flyway |
| ORM/Mapper | MyBatis-Plus |
| 前端框架 | Vue 3 |
| 前端构建 | Vite |
| 图标库 | `@phosphor-icons/vue` |
| 测试 | JUnit 5、AssertJ |

### 2.2 根目录结构

```text
.
├── pom.xml
├── docker-compose.yml
├── Makefile
├── README.md
├── docs/
├── src/
│   ├── main/
│   │   ├── java/dev/omni/
│   │   └── resources/
│   └── test/java/dev/omni/
└── web/
    ├── package.json
    ├── vite.config.js
    └── src/
```

### 2.3 后端主要包结构

```text
src/main/java/dev/omni/agent/
├── api/rest
├── application
│   ├── model
│   └── port/out
├── domain
│   ├── exception
│   ├── model
│   └── repository
└── infrastructure
    ├── concurrency
    ├── llm
    ├── persistence
    ├── tool
    └── workspace
```

各包职责如下：

| 包 | 职责 |
| --- | --- |
| `api/rest` | HTTP Controller、请求响应 DTO、异常映射 |
| `application` | 用例编排、Agent 循环、审批恢复、Run 查询 |
| `application/model` | 应用层返回模型和运行记录模型 |
| `application/port/out` | 应用层依赖的外部能力端口 |
| `domain/model` | 领域聚合和值对象 |
| `domain/repository` | 领域仓储端口 |
| `infrastructure/llm` | GLM 模型协议适配 |
| `infrastructure/tool` | 工具实现与工具目录 |
| `infrastructure/workspace` | 工作区路径解析、文件操作、补丁应用 |
| `infrastructure/persistence` | 内存仓储与 MyBatis 持久化适配 |
| `infrastructure/concurrency` | 会话锁实现 |

## 3. 本地运行

### 3.1 环境要求

本地需要准备：

- JDK 17
- Maven 3.9 或兼容版本
- Node.js 与 npm
- Docker Desktop 或可用的 Docker Engine
- GLM API Key

### 3.2 初始化配置

复制环境变量模板：

```bash
cp .env.example .env
```

常用环境变量如下：

| 变量 | 说明 | 默认值 |
| --- | --- | --- |
| `OMNI_PORT` | 后端 HTTP 端口 | `8080` |
| `OMNI_ROOT_DIR` | Agent 可访问的工作区根目录 | 当前工作目录 |
| `OMNI_ALLOW_WRITES` | 写入能力开关 | `false` |
| `OMNI_MAX_ITERATIONS` | Agent 循环最大轮数 | `8` |
| `OMNI_GLM_BASE_URL` | GLM API Base URL | `https://open.bigmodel.cn/api/paas/v4` |
| `OMNI_GLM_API_KEY` | GLM API Key | 空 |
| `OMNI_GLM_MODEL` | GLM 模型名称 | `glm-5.1` |
| `OMNI_GLM_TIMEOUT` | GLM 请求超时 | `60s` |
| `OMNI_DATASOURCE_URL` | MySQL JDBC URL | 由 MySQL 变量拼接 |
| `OMNI_MYSQL_USER` | MySQL 用户名 | `omni` |
| `OMNI_MYSQL_PASSWORD` | MySQL 密码 | `omni` |

启动前至少需要设置：

```bash
export OMNI_GLM_API_KEY="your_api_key"
export OMNI_ROOT_DIR="$PWD"
```

### 3.3 启动 MySQL

```bash
docker compose up -d mysql
```

`docker-compose.yml` 会启动一个 MySQL 8.4 容器，容器名称为 `omni-mysql`。数据库默认名称、账号、密码都可以通过 `.env` 调整。

后端启动时，Flyway 会读取 `src/main/resources/db/migration/V1__agent_core.sql` 并创建以下表：

- `agent_conversations`
- `agent_messages`
- `agent_runs`
- `agent_run_events`
- `agent_approval_requests`

### 3.4 启动后端

默认使用 MySQL 持久化：

```bash
mvn spring-boot:run
```

如果只想快速启动后端，不连接 MySQL，可以使用 `memory` profile：

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=memory
```

`memory` profile 会排除 DataSource、Flyway、MyBatis-Plus 自动配置，并启用内存仓储实现。

### 3.5 启动前端

```bash
cd web
npm install
npm run dev
```

访问：

```text
http://localhost:5173
```

Vite 配置会把 `/api` 请求代理到：

```text
http://localhost:8080
```

## 4. 构建与验证

### 4.1 后端测试

```bash
mvn test
```

### 4.2 后端打包

```bash
mvn package
```

### 4.3 前端构建

```bash
cd web
npm run build
```

### 4.4 一键命令

项目根目录提供 `Makefile`：

```bash
make backend
make frontend
make test
make build
```

其中 `make build` 会先执行后端 `mvn package`，再执行前端 `npm run build`。

## 5. 后端分层设计

### 5.1 分层关系

项目采用模块化单体结构。当前主要限界上下文是 `agent`。

```text
api/rest
  -> application
  -> domain

infrastructure
  -> application ports
  -> domain repository ports
```

依赖方向为：

- Controller 依赖应用服务。
- 应用服务依赖领域模型和端口接口。
- 基础设施实现端口接口。
- 领域层不依赖 Spring、Jackson、HTTP、GLM、MyBatis 或数据库实体。

### 5.2 分层价值

该结构带来以下工程收益：

- 模型供应商协议不会扩散到应用层。
- 数据库实体不会进入领域模型。
- Controller 不直接操作数据库。
- 文件系统、模型、工具、锁、仓储都可以替换实现。
- 单元测试可以使用内存仓储和测试模型替身。

### 5.3 主要端口

| 端口 | 所在位置 | 职责 |
| --- | --- | --- |
| `LanguageModel` | `application/port/out` | 调用模型并返回文本或工具调用 |
| `ToolCatalog` | `application/port/out` | 提供工具定义并执行工具 |
| `ConversationLock` | `application/port/out` | 对同一会话串行化执行 |
| `AgentRunRepository` | `application/port/out` | 存取 Agent Run 和 Run Event |
| `ApprovalRequestRepository` | `application/port/out` | 存取审批请求 |
| `WorkspacePatchApplier` | `application/port/out` | 执行已批准的文件补丁 |
| `ConversationRepository` | `domain/repository` | 存取 `Conversation` 聚合 |

## 6. 一次对话请求的完整执行流程

### 6.1 HTTP 入口

用户在前端发送消息后，前端调用：

```http
POST /api/conversations/{conversationId}/turns
```

请求体：

```json
{
  "message": "请分析这个项目的工具调用流程"
}
```

后端入口是 `ConversationController.chat()`。

### 6.2 用例编排

`ConversationController` 调用 `ConversationApplicationService.chat()`。

应用服务执行以下步骤：

1. 将字符串形式的 `conversationId` 包装为 `ConversationId`。
2. 通过 `ConversationLock.withLock()` 对当前会话加锁。
3. 从 `ConversationRepository` 加载 `Conversation` 聚合。
4. 记录当前聚合版本 `expectedVersion`。
5. 创建 `AgentRun`。
6. 调用 `AgentEngine.chat()` 执行 Agent 循环。
7. 使用 `repository.update(conversation, expectedVersion)` 保存聚合。
8. 根据执行结果更新 `AgentRun` 状态。
9. 返回 `ChatTurnResult`。

### 6.3 AgentEngine 循环

`AgentEngine` 是 Agent 运行逻辑的核心类。执行流程如下：

```text
追加用户消息
记录 user_message_appended 事件
读取工具定义列表
进入循环
  记录 model_request_started 事件
  调用 LanguageModel.complete()
  记录 model_request_completed 事件
  如果模型返回文本
    追加 assistant 消息
    记录 run_completed 事件
    返回 COMPLETED
  如果模型返回 tool_calls
    追加 assistant tool-call 消息
    逐个执行工具
      工具普通完成
        追加 tool result 消息
        记录 tool_result_completed 事件
      工具请求审批
        记录 approval_requested 事件
        返回 PENDING_APPROVAL
超过最大循环次数
  抛出 AgentExecutionException
```

循环次数由 `omni.max-iterations` 控制，默认值是 `8`。

### 6.4 消息历史变化

一次带工具调用的完整回合通常会产生以下消息序列：

```text
1. user       用户输入
2. assistant  模型返回工具调用
3. tool       工具执行结果
4. assistant  模型基于工具结果生成最终回答
```

这些消息都保存在 `Conversation` 聚合中，并在下一次模型请求时作为上下文传给模型。

### 6.5 返回结果结构

`POST /api/conversations/{id}/turns` 返回：

```json
{
  "runId": "run-id",
  "status": "COMPLETED",
  "approval": null,
  "text": "最终回复",
  "toolResults": [],
  "iterations": 1,
  "conversation": {
    "id": "conversation-id",
    "title": "会话标题",
    "messages": [],
    "messageCount": 2,
    "version": 2
  }
}
```

如果需要人工审批，`status` 为 `PENDING_APPROVAL`，`approval` 字段包含目标文件、diff 和审批 ID。

## 7. 领域模型

### 7.1 Conversation 聚合

`Conversation` 是当前核心聚合根。它负责维护：

- 会话 ID
- 标题
- 归档状态
- 消息列表
- 创建时间
- 更新时间
- 聚合版本

聚合提供的方法包括：

| 方法 | 作用 |
| --- | --- |
| `create()` | 创建新会话 |
| `reconstitute()` | 从持久化数据恢复聚合 |
| `copy()` | 创建防御性副本 |
| `addUserMessage()` | 添加用户消息 |
| `addAssistantMessage()` | 添加模型文本消息 |
| `addAssistantToolCalls()` | 添加模型工具调用消息 |
| `addToolResult()` | 添加工具结果消息 |
| `rename()` | 修改标题 |
| `archive()` | 归档会话 |
| `clear()` | 清空消息 |

每次有效状态变化都会调用内部 `touch()`，更新 `updatedAt` 并递增 `version`。

### 7.2 标题规则

会话默认标题是：

```text
New conversation
```

当第一条用户消息写入时，如果标题仍为默认值，聚合会根据用户消息生成标题。标题处理规则：

- 去除首尾空白。
- 将连续空白规范为单个空格。
- 最大长度为 48 个 Unicode code point。
- 手动重命名时，空标题会被拒绝。

### 7.3 Message

`Message` 表示模型上下文中的一条消息。主要字段包括：

| 字段 | 含义 |
| --- | --- |
| `id` | 消息 ID |
| `role` | 消息角色 |
| `text` | 文本内容 |
| `toolCalls` | 模型请求的工具调用列表 |
| `toolCallId` | 工具结果关联的调用 ID |
| `toolError` | 工具执行是否失败 |
| `createdAt` | 创建时间 |

消息角色由 `MessageRole` 表示，当前包括：

- `USER`
- `ASSISTANT`
- `TOOL`

### 7.4 ToolCall

`ToolCall` 表示模型要求执行的一个工具调用：

| 字段 | 含义 |
| --- | --- |
| `id` | 模型生成的工具调用 ID |
| `name` | 工具名称 |
| `arguments` | JSON 字符串形式的工具参数 |

工具调用 ID 用于把工具结果消息和模型请求关联起来。

## 8. 应用层编排

### 8.1 ConversationApplicationService

`ConversationApplicationService` 负责会话相关用例：

- 创建会话
- 获取会话详情
- 获取未归档会话列表
- 执行对话回合
- 清空会话消息
- 修改会话标题
- 归档会话

它不是领域对象，也不是基础设施适配器。它的职责是协调仓储、锁、Agent 引擎、运行记录和时钟。

执行对话回合时，它会保存 `expectedVersion`。Agent 循环结束后，仓储更新必须基于该版本完成。如果数据库中的版本已经变化，则抛出并发修改异常。

### 8.2 AgentEngine

`AgentEngine` 负责模型与工具之间的循环编排。

它不关心 HTTP、数据库、MySQL 表结构和前端状态。它只依赖：

- `LanguageModel`
- `ToolCatalog`
- `OmniProperties`
- `Clock`
- `AgentRunRepository`

`AgentEngine` 的关键设计点：

- 模型无状态，完整上下文来自 `Conversation.messages()`。
- 工具定义在每次循环前由 `ToolCatalog.definitions()` 提供。
- 工具调用结果通过 `Conversation.addToolResult()` 写回消息历史。
- 工具执行失败不会直接中断循环，而是作为带错误标记的工具结果返回给模型。
- 达到最大循环次数时抛出应用异常。

### 8.3 ApprovalApplicationService

`ApprovalApplicationService` 负责审批决策后的恢复流程。

批准补丁时，执行步骤如下：

1. 加载 `ApprovalRequest`。
2. 校验状态必须为 `PENDING`。
3. 对对应会话加锁。
4. 加载 `Conversation` 和 `AgentRun`。
5. 将审批状态更新为 `APPROVED`。
6. 调用 `WorkspacePatchApplier.apply()` 应用补丁。
7. 写入工具结果消息。
8. 调用 `AgentEngine.resume()` 恢复 Agent 循环。
9. 保存聚合并更新 Run 状态。

拒绝补丁时，流程类似，但不会调用补丁应用器，而是写入一条表示拒绝的工具结果，然后恢复 Agent 循环。

### 8.4 RunApplicationService

`RunApplicationService` 提供运行记录查询能力：

- `GET /api/runs/{runId}`
- `GET /api/runs/{runId}/events`

Run Event 用于前端 Inspector 展示模型请求、工具调用、审批和补丁应用等内部状态。

## 9. 模型适配层

### 9.1 LanguageModel 端口

应用层通过 `LanguageModel` 调用模型：

```java
ModelResponse complete(ModelRequest request);
```

`ModelRequest` 包含：

- 系统级指令文本
- 当前会话消息列表
- 工具定义列表

`ModelResponse` 有两类结果：

- 文本回复
- 工具调用列表

### 9.2 GlmLanguageModel

`GlmLanguageModel` 是 GLM OpenAI-compatible 协议适配器。它负责：

- 读取 `OmniProperties.Glm` 配置。
- 构造 `/chat/completions` 请求地址。
- 设置 Bearer Token。
- 把领域消息转换为供应商消息格式。
- 把工具定义转换为 function calling 格式。
- 解析模型响应中的文本或工具调用。
- 将 HTTP 错误和解析错误转换为 `ModelInvocationException`。

该类位于基础设施层，模型供应商协议不会进入领域层。

### 9.3 工具调用参数处理

模型返回的工具参数可能是字符串，也可能是 JSON 对象。`GlmLanguageModel.normalizeArguments()` 会统一转换为 JSON 字符串，后续由 `SpringToolCatalog` 用 Jackson 解析为 `Map<String, Object>`。

## 10. 工具系统

### 10.1 AgentTool 接口

每个工具实现 `AgentTool`：

```java
public interface AgentTool {
    String name();
    String description();
    Map<String, Object> parameterSchema();
    boolean readOnly();
    String execute(Map<String, Object> arguments) throws Exception;
}
```

对于需要运行上下文的工具，可以重写：

```java
ToolExecutionOutcome execute(
    ToolCall call,
    Map<String, Object> arguments,
    ToolExecutionContext context
) throws Exception;
```

### 10.2 SpringToolCatalog

`SpringToolCatalog` 通过构造函数接收所有 Spring Bean 形式的 `AgentTool`。它执行以下工作：

- 按工具名称建立 Map。
- 校验工具名称不能重复。
- 返回排序后的工具定义。
- 根据模型返回的工具名称查找工具。
- 解析 JSON 参数。
- 捕获工具异常并转换为 `ToolExecutionResult`。

工具失败的返回结构会标记 `error=true`。这类失败会进入模型上下文，由模型决定如何继续响应。

### 10.3 内置工具

当前内置工具如下：

| 工具 | 只读 | 作用 |
| --- | --- | --- |
| `echo` | 是 | 原样返回输入文本，用于验证工具链路 |
| `get_current_time` | 是 | 返回运行机器的当前时间和时区 |
| `list_files` | 是 | 列出工作区文件和目录 |
| `search_files` | 是 | 在工作区文本文件中搜索关键词 |
| `read_file` | 是 | 读取工作区文本文件，可指定行范围 |
| `propose_file_patch` | 否 | 创建文件补丁审批请求 |

### 10.4 工作区路径安全

文件工具通过 `WorkspacePathResolver` 解析路径。路径规则：

- 相对路径会基于 `OMNI_ROOT_DIR` 解析。
- 绝对路径必须位于 `OMNI_ROOT_DIR` 内部。
- 规范化后越过根目录的路径会被拒绝。

这一规则适用于文件列表、文件读取、搜索和补丁目标路径。

### 10.5 文件读取限制

`WorkspaceFiles` 对读取和搜索设置了边界：

| 能力 | 限制 |
| --- | --- |
| `read_file` | 最大读取 512 KB |
| `search_files` | 单文件最大搜索 1 MB |
| `list_files` | 最多返回 300 个条目 |
| `list_files` | 最大深度限制为 8 |
| `search_files` | 最多返回 200 条匹配 |

工具会跳过常见大目录：

- `.git`
- `target`
- `node_modules`
- `dist`
- `.idea`
- `.vscode`

二进制文件通过空字节检测并拒绝作为文本读取。

## 11. 文件补丁审批机制

### 11.1 设计目标

文件修改属于有副作用操作。当前实现要求模型只能提出修改请求，不能直接写入文件。真正写入必须经过审批接口。

### 11.2 propose_file_patch

`propose_file_patch` 参数包括：

| 参数 | 说明 |
| --- | --- |
| `path` | 相对工作区的目标文件路径 |
| `unifiedDiff` | unified diff |
| `reason` | 修改原因 |

工具执行时会：

1. 校验必须处于 Agent Run 上下文。
2. 规范化目标路径。
3. 创建 `ApprovalRequest`。
4. 保存审批请求。
5. 返回 `ToolExecutionOutcome.pendingApproval()`。

此时不会写入目标文件。

### 11.3 Pending Approval 状态

当 `AgentEngine` 发现工具结果需要审批时：

- 记录 `approval_requested` Run Event。
- 返回 `ChatResult.pendingApproval()`。
- 不写入 tool result 消息。
- 暂停当前 Agent 循环。

前端收到响应后会展示审批面板，包含：

- 目标文件路径
- 修改原因
- unified diff
- Approve 按钮
- Reject 按钮

### 11.4 批准后的恢复

批准接口：

```http
POST /api/approvals/{approvalId}/approve
```

后端调用 `UnifiedDiffPatchApplier` 应用补丁。补丁应用器会：

- 读取目标文件当前内容。
- 解析 unified diff hunk。
- 校验上下文行和删除行必须与当前文件一致。
- 生成修改后的内容。
- 写回文件。

写入成功后，系统把补丁结果作为 tool result 追加到会话，再调用 `AgentEngine.resume()`，让模型基于该工具结果继续生成回答。

### 11.5 拒绝后的恢复

拒绝接口：

```http
POST /api/approvals/{approvalId}/reject
```

拒绝时不会写文件。系统会把拒绝信息作为 tool result 追加到会话，然后恢复 Agent 循环。

### 11.6 当前补丁能力边界

当前 `UnifiedDiffPatchApplier` 支持基础 unified diff hunk 应用。需要注意：

- hunk 行号必须与当前文件匹配。
- 上下文行必须与当前文件匹配。
- 不匹配会抛出参数异常。
- 当前实现适合教学和小规模补丁演示，复杂补丁能力后续仍需增强。

## 12. 持久化设计

### 12.1 默认持久化路径

默认 profile 使用 MySQL、Flyway、MyBatis-Plus。

启动时：

1. Spring Boot 创建 DataSource。
2. Flyway 执行 migration。
3. MyBatis-Plus 注册 Mapper。
4. Spring 启用 `@Profile("!memory")` 的仓储实现。

### 12.2 数据表

#### agent_conversations

保存会话聚合根的基础状态：

| 字段 | 说明 |
| --- | --- |
| `id` | 会话 ID |
| `title` | 标题 |
| `archived` | 是否归档 |
| `version` | 聚合版本 |
| `created_at` | 创建时间 |
| `updated_at` | 更新时间 |

#### agent_messages

保存会话消息：

| 字段 | 说明 |
| --- | --- |
| `id` | 消息 ID |
| `conversation_id` | 所属会话 |
| `sequence_no` | 会话内顺序号 |
| `role` | 消息角色 |
| `text` | 文本 |
| `tool_calls_json` | 工具调用 JSON |
| `tool_call_id` | 工具结果关联调用 ID |
| `tool_error` | 工具结果是否失败 |
| `created_at` | 创建时间 |

`conversation_id + sequence_no` 有唯一约束，用于保持消息顺序。

#### agent_runs

保存一次 Agent 回合：

| 字段 | 说明 |
| --- | --- |
| `id` | Run ID |
| `conversation_id` | 所属会话 |
| `status` | 运行状态 |
| `error_message` | 错误消息 |
| `created_at` | 创建时间 |
| `updated_at` | 更新时间 |
| `completed_at` | 完成时间 |

#### agent_run_events

保存 Run 内部事件：

| 字段 | 说明 |
| --- | --- |
| `id` | 事件 ID |
| `run_id` | 所属 Run |
| `sequence_no` | Run 内顺序号 |
| `type` | 事件类型 |
| `message` | 事件说明 |
| `payload_json` | 结构化载荷 |
| `created_at` | 创建时间 |

#### agent_approval_requests

保存审批请求：

| 字段 | 说明 |
| --- | --- |
| `id` | 审批 ID |
| `conversation_id` | 所属会话 |
| `run_id` | 所属 Run |
| `tool_call_id` | 对应工具调用 |
| `target_path` | 目标文件 |
| `unified_diff` | 文件补丁 |
| `reason` | 修改原因 |
| `status` | 审批状态 |
| `response_message` | 审批意见 |
| `created_at` | 创建时间 |
| `decided_at` | 决策时间 |

### 12.3 MyBatisConversationRepository

`MyBatisConversationRepository` 实现 `ConversationRepository`。关键逻辑：

- `add()` 插入 conversation，再插入消息。
- `findById()` 读取 conversation record，再按 `sequence_no` 读取消息。
- `findAll()` 返回未归档会话。
- `update()` 使用 `id + expectedVersion` 更新会话记录。
- 更新成功后删除旧消息并重新插入当前聚合消息。

更新条件如下：

```text
WHERE id = ? AND version = ?
```

如果影响行数为 0：

- 数据不存在，抛出会话不存在异常。
- 数据存在但版本不一致，抛出并发修改异常。

### 12.4 内存仓储

`memory` profile 使用：

- `InMemoryConversationRepository`
- `InMemoryAgentRunRepository`
- `InMemoryApprovalRequestRepository`

内存实现主要用于：

- 单元测试
- 不启动 MySQL 的本地调试
- 验证端口与适配器边界

内存仓储会返回聚合副本，避免调用方直接修改仓储内部状态。

## 13. 并发控制与一致性

### 13.1 会话级锁

`InMemoryConversationLock` 使用 `ConcurrentHashMap<ConversationId, ReentrantLock>` 保存锁对象。

执行同一个会话的回合时，会被串行化：

```text
withLock(conversationId, action)
```

锁是公平锁：

```java
new ReentrantLock(true)
```

它避免同一会话的多个请求同时调用模型和修改聚合。

### 13.2 乐观版本

会话聚合的 `version` 是持久化一致性的第二层保障。

应用服务加载聚合后记录 `expectedVersion`。保存时仓储必须用该版本作为更新条件。这样可以避免陈旧聚合覆盖新状态。

### 13.3 模型失败处理

如果模型调用失败，应用服务会尝试保留已经加入聚合的用户消息。

处理逻辑：

- 如果聚合版本没有变化，说明没有新消息需要保存。
- 如果聚合版本已变化，则尝试用原始 `expectedVersion` 保存聚合。
- Run 状态更新为 `FAILED`。
- HTTP 层返回 `502 Bad Gateway`。

### 13.4 工具失败处理

工具失败和模型失败的处理不同：

| 类型 | 处理方式 |
| --- | --- |
| 工具不存在 | 转成 `toolError=true` 的工具结果 |
| 工具参数无法解析 | 转成 `toolError=true` 的工具结果 |
| 工具执行抛异常 | 转成 `toolError=true` 的工具结果 |
| 模型调用失败 | 抛出应用异常，HTTP 返回错误 |

这种设计使模型可以读取工具失败信息，并决定是否重试、调整参数或向用户说明失败原因。

## 14. HTTP API

### 14.1 会话 API

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/conversations` | 创建会话 |
| `GET` | `/api/conversations` | 获取未归档会话列表 |
| `GET` | `/api/conversations/{id}` | 获取会话详情 |
| `PATCH` | `/api/conversations/{id}` | 修改会话标题 |
| `POST` | `/api/conversations/{id}/archive` | 归档会话 |
| `DELETE` | `/api/conversations/{id}/messages` | 清空会话消息 |
| `POST` | `/api/conversations/{id}/turns` | 执行一个 Agent 回合 |

### 14.2 审批 API

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/approvals/{id}/approve` | 批准补丁并继续 Agent 循环 |
| `POST` | `/api/approvals/{id}/reject` | 拒绝补丁并继续 Agent 循环 |

### 14.3 Run API

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/runs/{id}` | 获取 Run 状态 |
| `GET` | `/api/runs/{id}/events` | 获取 Run 事件序列 |

### 14.4 Runtime API

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/tools` | 获取已注册工具定义 |
| `GET` | `/api/config` | 获取脱敏运行配置 |

### 14.5 错误响应

统一错误结构：

```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "错误说明",
  "path": "/api/example",
  "timestamp": "2026-06-17T00:00:00Z"
}
```

错误映射：

| 异常 | HTTP 状态 |
| --- | --- |
| 参数校验失败 | `400` |
| 非法参数 | `400` |
| 非法状态 | `400` |
| 会话不存在 | `404` |
| Run 不存在 | `404` |
| 审批不存在 | `404` |
| 聚合版本冲突 | `409` |
| 模型调用失败 | `502` |
| Agent 循环失败 | `502` |

## 15. 前端工作台

### 15.1 前端结构

```text
web/src/
├── api.js
├── App.vue
├── main.js
├── style.css
└── components/
    ├── ChatWorkspace.vue
    ├── InspectorPanel.vue
    └── OmniSidebar.vue
```

### 15.2 api.js

`api.js` 封装所有后端请求：

- 自动设置 `Content-Type: application/json`
- 解析 JSON 响应
- 对非 2xx 响应抛出带 `status` 的 Error
- 暴露会话、审批、Run、配置、工具相关函数

### 15.3 App.vue

`App.vue` 是前端状态协调层，维护：

- 当前运行配置
- 工具列表
- 当前会话
- 会话列表
- 消息列表
- 当前 Run
- Run Events
- 当前审批请求
- loading 状态
- error 状态
- 侧边栏和 Inspector 开关

浏览器使用 `localStorage` 保存当前会话 ID：

```text
omni.currentConversationId
```

页面加载时：

1. 请求 `/api/config` 和 `/api/tools`。
2. 从 `localStorage` 读取当前会话 ID。
3. 尝试加载该会话。
4. 如果会话不存在，创建新会话。
5. 刷新会话列表。

### 15.4 ChatWorkspace.vue

中间工作区负责：

- 显示会话标题和 ID。
- 展示错误提示。
- 展示文件补丁审批面板。
- 展示消息流。
- 展示模型工具调用。
- 展示工具结果。
- 发送用户输入。
- 触发重命名、清空、归档、审批操作。

当用户发送消息时，前端会先追加一条 optimistic 用户消息。后端返回真实会话快照后，前端使用后端数据替换本地消息列表。

### 15.5 InspectorPanel.vue

右侧 Inspector 提供三类视图：

| Tab | 内容 |
| --- | --- |
| `State` | 消息数量、工具调用数量、会话 ID、版本、完整消息历史 |
| `Runtime` | 模型、Base URL、工作区、循环限制、写入配置 |
| `Run` | 当前 Run ID、状态、Run Event 时间线 |

该面板的作用是让学习者观察后端真实状态，而不是只查看最终回答。

### 15.6 OmniSidebar.vue

左侧侧边栏负责：

- 显示连接状态。
- 显示模型和 API Key 配置状态。
- 显示会话列表。
- 创建新会话。
- 切换会话。
- 显示已注册工具。
- 显示产品能力阶段。

## 16. 测试体系

### 16.1 当前测试范围

当前测试覆盖：

| 测试文件 | 覆盖内容 |
| --- | --- |
| `ConversationTest` | 聚合消息、标题、版本、归档、清空、领域校验 |
| `ConversationApplicationServiceTest` | 会话创建、加载、列表、失败持久化、并发串行 |
| `AgentEngineTest` | 工具循环、审批暂停 |
| `InMemoryConversationRepositoryTest` | 内存仓储乐观锁、防御性副本 |
| `SpringToolCatalogTest` | 未知工具和参数错误转工具结果 |
| `WorkspacePathResolverTest` | 工作区路径规范化与越界拒绝 |
| `UnifiedDiffPatchApplierTest` | unified diff 应用 |
| `ProposeFilePatchToolTest` | 补丁工具只创建审批、不写文件 |

### 16.2 运行测试

```bash
mvn test
```

### 16.3 测试设计特点

当前测试采用以下策略：

- 领域层直接测试聚合行为。
- 应用层使用内存仓储和测试模型替身。
- 工具系统使用真实 `SpringToolCatalog` 与工具实例。
- 工作区测试使用 JUnit `@TempDir`。
- MySQL 集成测试尚未补齐。

### 16.4 后续测试建议

建议后续补充：

- MyBatis 版 `ConversationRepository` 集成测试。
- Flyway 空库迁移测试。
- API Controller 集成测试。
- 前端组件测试。
- 端到端测试。
- 审批流程完整集成测试。
- 复杂 unified diff 测试。

## 17. 常见开发任务

### 17.1 新增一个只读工具

步骤：

1. 在 `dev.omni.agent.infrastructure.tool` 或其子包下创建类。
2. 实现 `AgentTool`。
3. 添加 `@Component`。
4. 实现 `name()`、`description()`、`parameterSchema()`、`readOnly()`。
5. 在 `execute()` 中实现逻辑。
6. 添加工具测试。

示例结构：

```java
@Component
public class ExampleTool implements AgentTool {
    @Override
    public String name() {
        return "example";
    }

    @Override
    public String description() {
        return "示例工具";
    }

    @Override
    public Map<String, Object> parameterSchema() {
        return Map.of("type", "object", "properties", Map.of());
    }

    @Override
    public boolean readOnly() {
        return true;
    }

    @Override
    public String execute(Map<String, Object> arguments) {
        return "ok";
    }
}
```

Spring 会自动把该工具注入 `SpringToolCatalog`。

### 17.2 新增需要审批的工具

需要审批的工具应重写带 `ToolExecutionContext` 的 `execute()` 方法。

关键要求：

- 必须校验 `context.hasRun()`。
- 必须创建审批请求。
- 不应直接执行副作用。
- 返回 `ToolExecutionOutcome.pendingApproval()`。
- 审批后的副作用应由应用服务统一处理。

如果新增的审批类型不是文件补丁，建议先扩展 `ApprovalRequest`，让审批请求支持类型字段。

### 17.3 替换模型供应商

替换模型供应商时，不需要修改 `AgentEngine`。推荐步骤：

1. 新增一个 `LanguageModel` 实现类。
2. 读取独立配置。
3. 把 `ModelRequest` 转换为目标供应商协议。
4. 把供应商响应转换为 `ModelResponse`。
5. 对错误统一抛出 `ModelInvocationException`。
6. 使用 Spring profile 或条件 Bean 控制启用哪个实现。

### 17.4 扩展持久化字段

扩展持久化时应按以下顺序：

1. 修改领域模型或应用模型。
2. 新增 Flyway migration。
3. 修改 MyBatis record。
4. 修改 Mapper 或仓储转换逻辑。
5. 更新内存仓储测试。
6. 增加数据库集成测试。
7. 更新 API response。
8. 更新前端展示。

不要把数据库 record 直接返回给 Controller。

### 17.5 增加前端状态

前端状态应优先从后端真实响应获取。新增状态时建议：

1. 明确后端 API 返回字段。
2. 在 `api.js` 增加请求封装。
3. 在 `App.vue` 管理跨组件状态。
4. 通过 props 传给展示组件。
5. 通过 emit 触发行为。
6. 保持 loading、empty、error 状态可用。

## 18. 学习路线

### 18.1 第一阶段：理解工程启动

建议学习顺序：

1. 阅读 `README.md`。
2. 启动 MySQL。
3. 启动后端。
4. 启动前端。
5. 调用一次普通对话。
6. 打开 Inspector 查看消息历史和 Run Events。

掌握目标：

- 知道前端如何访问后端。
- 知道后端如何读取配置。
- 知道数据库表何时创建。

### 18.2 第二阶段：理解领域模型

阅读：

- `Conversation.java`
- `Message.java`
- `ToolCall.java`
- `ConversationRepository.java`
- `ConversationTest.java`

掌握目标：

- 理解聚合根。
- 理解消息历史为什么由 `Conversation` 管理。
- 理解 `version` 的作用。
- 理解领域层为什么不能依赖基础设施。

### 18.3 第三阶段：理解 Agent Loop

阅读：

- `AgentEngine.java`
- `LanguageModel.java`
- `ModelRequest.java`
- `ModelResponse.java`
- `ToolCatalog.java`
- `AgentEngineTest.java`

掌握目标：

- 理解模型文本回复和工具调用两种结果。
- 理解工具结果如何回填到消息历史。
- 理解最大迭代次数为什么必要。
- 理解工具失败和模型失败的边界差异。

### 18.4 第四阶段：理解工具系统

阅读：

- `AgentTool.java`
- `SpringToolCatalog.java`
- `EchoTool.java`
- `CurrentTimeTool.java`
- `ListFilesTool.java`
- `SearchFilesTool.java`
- `ReadFileTool.java`

掌握目标：

- 理解工具 JSON Schema 的作用。
- 理解 Spring Bean 自动注册工具。
- 理解只读工具与写入工具的差异。
- 能够新增一个只读工具并写测试。

### 18.5 第五阶段：理解审批流程

阅读：

- `ProposeFilePatchTool.java`
- `ApprovalApplicationService.java`
- `ApprovalRequest.java`
- `UnifiedDiffPatchApplier.java`
- `ProposeFilePatchToolTest.java`

掌握目标：

- 理解副作用操作为什么拆成提出请求与批准执行。
- 理解审批如何暂停 Agent Loop。
- 理解审批后如何恢复 Agent Loop。
- 理解补丁上下文校验。

### 18.6 第六阶段：理解持久化

阅读：

- `V1__agent_core.sql`
- `MyBatisConversationRepository.java`
- `MyBatisAgentRunRepository.java`
- `MyBatisApprovalRequestRepository.java`
- `InMemoryConversationRepository.java`

掌握目标：

- 理解领域聚合与数据库 record 的转换。
- 理解消息顺序如何持久化。
- 理解乐观锁更新条件。
- 理解内存仓储与数据库仓储的职责一致性。

### 18.7 第七阶段：理解前端工作台

阅读：

- `web/src/api.js`
- `web/src/App.vue`
- `web/src/components/ChatWorkspace.vue`
- `web/src/components/InspectorPanel.vue`
- `web/src/components/OmniSidebar.vue`

掌握目标：

- 理解前端如何保存当前会话 ID。
- 理解 optimistic 消息与后端快照的关系。
- 理解审批 UI 如何触发后端恢复流程。
- 理解 Inspector 如何呈现后端运行状态。

## 附录 A：关键源码索引

| 主题 | 文件 |
| --- | --- |
| Spring Boot 入口 | `src/main/java/dev/omni/OmniApplication.java` |
| 配置绑定 | `src/main/java/dev/omni/config/OmniProperties.java` |
| 会话聚合 | `src/main/java/dev/omni/agent/domain/model/Conversation.java` |
| 对话应用服务 | `src/main/java/dev/omni/agent/application/ConversationApplicationService.java` |
| Agent 循环 | `src/main/java/dev/omni/agent/application/AgentEngine.java` |
| 审批应用服务 | `src/main/java/dev/omni/agent/application/ApprovalApplicationService.java` |
| GLM 适配器 | `src/main/java/dev/omni/agent/infrastructure/llm/GlmLanguageModel.java` |
| 工具目录 | `src/main/java/dev/omni/agent/infrastructure/tool/SpringToolCatalog.java` |
| 工具接口 | `src/main/java/dev/omni/agent/infrastructure/tool/AgentTool.java` |
| 文件补丁工具 | `src/main/java/dev/omni/agent/infrastructure/tool/workspace/ProposeFilePatchTool.java` |
| 工作区路径解析 | `src/main/java/dev/omni/agent/infrastructure/workspace/WorkspacePathResolver.java` |
| 补丁应用 | `src/main/java/dev/omni/agent/infrastructure/workspace/UnifiedDiffPatchApplier.java` |
| MyBatis 会话仓储 | `src/main/java/dev/omni/agent/infrastructure/persistence/mybatis/MyBatisConversationRepository.java` |
| 数据库迁移 | `src/main/resources/db/migration/V1__agent_core.sql` |
| 会话 Controller | `src/main/java/dev/omni/agent/api/rest/ConversationController.java` |
| 审批 Controller | `src/main/java/dev/omni/agent/api/rest/ApprovalController.java` |
| Run Controller | `src/main/java/dev/omni/agent/api/rest/RunController.java` |
| 前端状态协调 | `web/src/App.vue` |
| 前端 API 封装 | `web/src/api.js` |
| 对话工作区 | `web/src/components/ChatWorkspace.vue` |
| 运行检查器 | `web/src/components/InspectorPanel.vue` |

## 附录 B：核心流程速查

### 普通文本回复

```text
前端 sendMessage
-> POST /api/conversations/{id}/turns
-> ConversationController.chat
-> ConversationApplicationService.chat
-> ConversationLock.withLock
-> ConversationRepository.findById
-> AgentRun.start
-> AgentEngine.chat
-> LanguageModel.complete
-> ModelResponse.text
-> Conversation.addAssistantMessage
-> ConversationRepository.update
-> AgentRunRepository.update(COMPLETED)
-> 前端刷新会话、Run、Run Events
```

### 工具调用回复

```text
AgentEngine.chat
-> LanguageModel.complete
-> ModelResponse.toolCalls
-> Conversation.addAssistantToolCalls
-> ToolCatalog.execute
-> AgentTool.execute
-> Conversation.addToolResult
-> LanguageModel.complete
-> ModelResponse.text
-> Conversation.addAssistantMessage
-> 返回 COMPLETED
```

### 文件补丁审批

```text
模型请求 propose_file_patch
-> ProposeFilePatchTool 创建 ApprovalRequest
-> AgentEngine 返回 PENDING_APPROVAL
-> 前端展示审批面板
-> 用户 Approve
-> ApprovalApplicationService.approve
-> WorkspacePatchApplier.apply
-> Conversation.addToolResult
-> AgentEngine.resume
-> 模型继续生成回答
-> 返回 COMPLETED
```

## 附录 C：当前工程边界

当前版本已经具备教学和原型产品所需的核心机制，但仍有明确边界：

- Shell 执行尚未实现。
- 流式输出尚未实现。
- MySQL 集成测试尚未补齐。
- 多工作区尚未实现。
- 用户身份、权限、多租户尚未实现。
- 生产级部署配置尚未完整。
- 复杂补丁能力仍需增强。

学习该项目时，应优先掌握已经实现的核心链路，再进入这些扩展方向。
