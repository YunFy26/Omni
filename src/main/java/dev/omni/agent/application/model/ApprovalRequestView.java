package dev.omni.agent.application.model;

import java.time.Instant;

public record ApprovalRequestView(
        String id,
        String conversationId,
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
    public static ApprovalRequestView from(ApprovalRequest approval) {
        return new ApprovalRequestView(
                approval.id(),
                approval.conversationId().value(),
                approval.runId(),
                approval.toolCallId(),
                approval.targetPath(),
                approval.unifiedDiff(),
                approval.reason(),
                approval.status(),
                approval.responseMessage(),
                approval.createdAt(),
                approval.decidedAt()
        );
    }
}
