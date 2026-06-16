# Omni 后端

后端采用 DDD 风格的模块化单体。当前只有 `agent` 限界上下文，但包结构和依赖
方向已经为后续拆分工作区、执行、权限、身份等上下文预留清晰边界。

## 职责

| 层 | 职责 |
| --- | --- |
| `domain` | Conversation 聚合、不变量、值对象、仓储端口 |
| `application` | 用例编排、Agent 循环、出站端口 |
| `infrastructure` | GLM、工具、锁和存储适配器 |
| `api` | HTTP 协议、DTO、状态码与错误边界 |

## 请求流程

```text
ConversationController
  -> ConversationApplicationService
  -> ConversationLock
  -> ConversationRepository.findById()
  -> AgentEngine.chat()
  -> LanguageModel.complete()
  -> ToolCatalog.execute()
  -> Conversation 记录消息
  -> ConversationRepository.update(expectedVersion)
```

## 当前适配器

- `GlmLanguageModel`：GLM OpenAI-compatible 协议。
- `SpringToolCatalog`：收集 Spring 中的 `AgentTool`。
- `InMemoryConversationRepository`：开发阶段内存存储。
- `InMemoryConversationLock`：单实例内逐会话公平锁。

内存存储不是最终产品方案。关系型数据库实现必须继续遵守
`ConversationRepository` 端口，并通过版本字段执行乐观更新。

更多内容：

- [DDD 架构说明](./ddd-architecture.md)
- [Agent Loop](./agent-loop.md)
