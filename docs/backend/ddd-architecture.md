# DDD 架构说明

## 限界上下文

当前 `agent` 上下文负责：

- 对话身份与生命周期
- 消息历史
- 单次 Agent 回合
- 模型调用与工具调用的编排
- Run/Event 运行记录
- 作为基础设施能力暴露的工作区文件读取和 Diff 审批

Shell 执行、权限、身份和计费尚未进入该上下文。实现这些能力时，应先判断它们是新
的限界上下文，还是 `agent` 的基础设施能力，避免把所有代码继续堆入一个通用
`core` 包。

## 聚合

`Conversation` 是当前唯一聚合根。外部代码不能直接修改内部消息列表，只能调用：

- `addUserMessage`
- `addAssistantMessage`
- `addAssistantToolCalls`
- `addToolResult`
- `rename`
- `archive`
- `clear`

每次有效变更都会更新 `updatedAt` 和 `version`。首条用户消息会生成默认标题。

## 端口与适配器

应用层通过端口表达需求：

- `LanguageModel`
- `ToolCatalog`
- `ConversationLock`
- `AgentRunRepository`
- `ApprovalRequestRepository`
- `WorkspacePatchApplier`

领域层通过 `ConversationRepository` 表达聚合持久化需求。GLM、Spring 工具发现、
MyBatis-Plus、工作区文件系统、内存 Map 和 `ReentrantLock` 都只是可替换适配器。

## 依赖规则

```text
api -------------> application ------> domain
infrastructure --> application ports
infrastructure --> domain repository ports
```

禁止：

- 在领域对象上添加 Spring、Jackson、MyBatis/JPA 注解。
- 从应用层直接引用 GLM 请求或响应结构。
- 让 Controller 直接操作 Repository。
- 用全局单例或 HTTP Session 隐藏 Conversation ID。
- 把数据库 `DO/Entity` 当作领域聚合直接返回。

## 持久化迁移

引入关系型数据库时建议按以下顺序：

1. 使用 Flyway 建立 `agent_conversations`、`agent_messages` 和运行/审批相关表。
2. 在 `infrastructure.persistence.mybatis` 添加数据库实体和 Mapper。
3. 实现 `ConversationRepository` 的数据库适配器。
4. 使用 `WHERE id = ? AND version = ?` 更新聚合版本。
5. 增加仓储契约测试，确保内存与数据库适配器行为一致。
6. 再实现会话列表、分页和归档用例。
