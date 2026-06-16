package dev.omni.agent.application.model;

import java.time.Instant;
import java.util.UUID;

import dev.omni.agent.domain.model.ConversationId;

public record ApprovalRequest(
        String id,
        ConversationId conversationId,
        String runId,
        String toolCallId,
        String targetPath,
        String unifiedDiff,
        String reason,
        ApprovalStatus status,
        String responseMessage,
        Instant createdAt,
        Instant decidedAt
) {
    public ApprovalRequest {
        if (id == null || id.isBlank() || conversationId == null || runId == null
                || runId.isBlank() || toolCallId == null || toolCallId.isBlank()
                || targetPath == null || targetPath.isBlank()
                || unifiedDiff == null || unifiedDiff.isBlank()
                || status == null || createdAt == null) {
            throw new IllegalArgumentException("审批请求状态无效");
        }
        id = id.trim();
        runId = runId.trim();
        toolCallId = toolCallId.trim();
        targetPath = targetPath.trim();
        reason = reason == null ? "" : reason.strip();
        responseMessage = responseMessage == null ? "" : responseMessage;
    }

    public static ApprovalRequest pending(
            ConversationId conversationId,
            String runId,
            String toolCallId,
            String targetPath,
            String unifiedDiff,
            String reason,
            Instant now
    ) {
        return new ApprovalRequest(
                UUID.randomUUID().toString(),
                conversationId,
                runId,
                toolCallId,
                targetPath,
                unifiedDiff,
                reason,
                ApprovalStatus.PENDING,
                "",
                now,
                null
        );
    }

    public ApprovalRequest approve(String message, Instant now) {
        return decide(ApprovalStatus.APPROVED, message, now);
    }

    public ApprovalRequest reject(String message, Instant now) {
        return decide(ApprovalStatus.REJECTED, message, now);
    }

    private ApprovalRequest decide(ApprovalStatus nextStatus, String message, Instant now) {
        if (status != ApprovalStatus.PENDING) {
            throw new IllegalStateException("审批请求已经处理");
        }
        return new ApprovalRequest(
                id,
                conversationId,
                runId,
                toolCallId,
                targetPath,
                unifiedDiff,
                reason,
                nextStatus,
                message,
                createdAt,
                now
        );
    }
}
