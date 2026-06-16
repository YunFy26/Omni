package dev.omni.agent.domain.model;

import java.time.Instant;
import java.util.List;

public record Message(
        MessageId id,
        MessageRole role,
        String text,
        List<ToolCall> toolCalls,
        String toolCallId,
        boolean toolError,
        Instant createdAt
) {
    public Message {
        if (id == null || role == null || createdAt == null) {
            throw new IllegalArgumentException("消息标识、角色和创建时间不能为空");
        }
        text = text == null ? "" : text;
        toolCalls = toolCalls == null ? List.of() : List.copyOf(toolCalls);
        toolCallId = toolCallId == null ? "" : toolCallId;

        if (role == MessageRole.USER && text.isBlank()) {
            throw new IllegalArgumentException("用户消息不能为空");
        }
        if (role == MessageRole.TOOL && toolCallId.isBlank()) {
            throw new IllegalArgumentException("工具结果必须关联 toolCallId");
        }
        if (role != MessageRole.TOOL && toolError) {
            throw new IllegalArgumentException("只有工具消息可以标记执行失败");
        }
    }

    public static Message user(String text, Instant now) {
        return new Message(
                MessageId.generate(),
                MessageRole.USER,
                text.trim(),
                List.of(),
                "",
                false,
                now
        );
    }

    public static Message assistant(String text, Instant now) {
        return new Message(
                MessageId.generate(),
                MessageRole.ASSISTANT,
                text,
                List.of(),
                "",
                false,
                now
        );
    }

    public static Message assistantToolCalls(List<ToolCall> calls, Instant now) {
        if (calls == null || calls.isEmpty()) {
            throw new IllegalArgumentException("工具调用列表不能为空");
        }
        return new Message(
                MessageId.generate(),
                MessageRole.ASSISTANT,
                "",
                calls,
                "",
                false,
                now
        );
    }

    public static Message toolResult(String toolCallId, String output, boolean error, Instant now) {
        return new Message(
                MessageId.generate(),
                MessageRole.TOOL,
                output,
                List.of(),
                toolCallId,
                error,
                now
        );
    }
}
