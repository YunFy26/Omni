# Omni Agent Loop

## 消息历史

模型本身无状态。`Conversation` 聚合保存消息历史，每轮调用通过
`LanguageModel` 端口发送完整快照。

## 工具循环

```text
用户消息写入 Conversation
  -> 创建 AgentRun 并记录 run event
  -> 调用 LanguageModel
  -> 返回文本：写入 assistant 消息并结束
  -> 返回 tool_calls：
       写入 assistant tool-call 消息
       ToolCatalog 执行每个调用
       若工具需要审批：创建 ApprovalRequest 并返回 PENDING_APPROVAL
       写入带 toolCallId 的 tool-result 消息
       再次调用模型
```

`AgentEngine` 最多执行 `omni.max-iterations` 轮，防止无限工具循环。

## 一致性

- `ConversationApplicationService` 对同一个 Conversation ID 加回合级锁。
- 仓储更新携带 `expectedVersion`，拒绝陈旧聚合覆盖新状态。
- 模型调用失败时，已经加入聚合的用户消息仍会持久化。
- 工具不存在、参数错误和执行失败不会中断回合，而是作为 Tool Result
  返回模型。
- 文件写入不能直接由工具完成，必须通过 `propose_file_patch` 创建审批请求。
- Approve 后服务端应用 patch、写入 tool result，并恢复 Agent Loop。
- Reject 后服务端写入“用户拒绝修改”工具结果，并恢复 Agent Loop。

## 错误边界

| 场景 | 行为 |
| --- | --- |
| 无效请求 | HTTP 400 |
| 对话不存在 | HTTP 404 |
| 版本冲突 | HTTP 409 |
| 模型或 Agent 循环失败 | HTTP 502 |
| 工具执行失败 | 写入 `toolError=true` 的工具消息 |
| 文件补丁待审批 | HTTP 200，`status=PENDING_APPROVAL` |
