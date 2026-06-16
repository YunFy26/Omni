# Omni

Omni 是一个用 Java 从零构建的 Coding Agent 产品。项目保持教学可读性，但不以
Demo 架构换取短期速度：会话、Agent 循环、模型协议、工具系统和持久化边界都采用
显式设计。

## 当前能力

- 显式 Conversation ID 与资源化 HTTP API
- `Conversation` 聚合维护完整消息历史
- GLM OpenAI-compatible 模型适配器
- 多轮 Tool Call / Tool Result 循环
- MySQL 8 + Flyway + MyBatis-Plus 持久化
- 会话列表、标题更新、归档和清空消息
- Run/Event 运行记录查询
- 工作区文件工具：`list_files`、`search_files`、`read_file`
- Diff 审批工具：`propose_file_patch`
- 同一会话回合级串行化
- 聚合版本与乐观并发校验
- 工具失败回填、模型失败跨 API 返回
- Vue 3 对话工作区、Diff 审批 UI 与真实 Run Inspector

## 技术栈

| 层 | 技术 |
| --- | --- |
| 后端 | Java 17、Spring Boot 3.5、Maven |
| 模型 | 智谱 GLM，OpenAI-compatible API |
| 持久化 | MySQL 8、Flyway、MyBatis-Plus |
| 前端 | Vue 3、Vite |
| 测试 | JUnit 5、AssertJ |

## 启动

```bash
cp .env.example .env
docker compose up -d mysql

export OMNI_GLM_API_KEY="your_api_key"
export OMNI_ROOT_DIR="$PWD"
mvn spring-boot:run
```

另一个终端：

```bash
cd web
npm install
npm run dev
```

访问 `http://localhost:5173`。

常用可选配置：

```bash
export OMNI_GLM_MODEL="glm-5.1"
export OMNI_GLM_BASE_URL="https://open.bigmodel.cn/api/paas/v4"
export OMNI_ROOT_DIR="$PWD"
export OMNI_MAX_ITERATIONS="8"
export OMNI_ALLOW_WRITES="false"
export OMNI_DATASOURCE_URL="jdbc:mysql://127.0.0.1:3306/omni?useUnicode=true&characterEncoding=utf8&connectionTimeZone=UTC"
export OMNI_MYSQL_USER="omni"
export OMNI_MYSQL_PASSWORD="omni"
```

## DDD 结构

```text
src/main/java/dev/omni/agent/
├── domain/
│   ├── model/            # Conversation 聚合、Message、值对象
│   ├── repository/       # ConversationRepository 端口
│   └── exception/
├── application/
│   ├── AgentEngine.java
│   ├── ConversationApplicationService.java
│   ├── model/
│   └── port/out/         # LanguageModel、ToolCatalog、ConversationLock
├── infrastructure/
│   ├── concurrency/
│   ├── llm/
│   ├── persistence/
│   │   └── mybatis/      # MyBatis-Plus entity/mapper/adapter
│   ├── workspace/
│   └── tool/
└── api/rest/
```

依赖方向始终指向内部：接口层和基础设施层依赖应用层，应用层依赖领域层，领域层
不依赖 Spring、Jackson、HTTP、数据库或模型供应商。

## HTTP API

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/conversations` | 创建对话 |
| `GET` | `/api/conversations` | 获取未归档对话列表 |
| `GET` | `/api/conversations/{id}` | 获取聚合快照 |
| `PATCH` | `/api/conversations/{id}` | 修改会话标题 |
| `POST` | `/api/conversations/{id}/archive` | 归档会话 |
| `POST` | `/api/conversations/{id}/turns` | 执行一个 Agent 回合 |
| `DELETE` | `/api/conversations/{id}/messages` | 清空对话消息 |
| `POST` | `/api/approvals/{id}/approve` | 批准文件补丁并恢复 Agent Loop |
| `POST` | `/api/approvals/{id}/reject` | 拒绝文件补丁并恢复 Agent Loop |
| `GET` | `/api/runs/{id}` | 获取 Agent Run |
| `GET` | `/api/runs/{id}/events` | 获取 Run 事件序列 |
| `GET` | `/api/tools` | 获取工具定义 |
| `GET` | `/api/config` | 获取脱敏运行配置 |

## 验证

```bash
docker compose up -d mysql
mvn test
mvn package
cd web && npm run build
```

## 产品化路线

当前详细开发计划见 [docs/roadmap.md](docs/roadmap.md)。

近期重点是 **阶段 4：Shell 执行与权限策略**，在文件工具和 Diff 审批稳定后接入
命令执行。详细设计见 [DDD 架构说明](docs/backend/ddd-architecture.md)
和 [Agent Loop](docs/backend/agent-loop.md)。
