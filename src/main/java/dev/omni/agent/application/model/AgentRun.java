package dev.omni.agent.application.model;

import java.time.Instant;
import java.util.UUID;

import dev.omni.agent.domain.model.ConversationId;

public record AgentRun(
        String id,
        ConversationId conversationId,
        AgentRunStatus status,
        String errorMessage,
        Instant createdAt,
        Instant updatedAt,
        Instant completedAt
) {
    public AgentRun {
        if (id == null || id.isBlank() || conversationId == null || status == null
                || createdAt == null || updatedAt == null) {
            throw new IllegalArgumentException("AgentRun 状态无效");
        }
        id = id.trim();
        errorMessage = errorMessage == null ? "" : errorMessage;
    }

    public static AgentRun start(ConversationId conversationId, Instant now) {
        return new AgentRun(
                UUID.randomUUID().toString(),
                conversationId,
                AgentRunStatus.RUNNING,
                "",
                now,
                now,
                null
        );
    }

    public AgentRun withStatus(AgentRunStatus nextStatus, String nextErrorMessage, Instant now) {
        return new AgentRun(
                id,
                conversationId,
                nextStatus,
                nextErrorMessage,
                createdAt,
                now,
                nextStatus == AgentRunStatus.COMPLETED || nextStatus == AgentRunStatus.FAILED
                        ? now
                        : completedAt
        );
    }
}
