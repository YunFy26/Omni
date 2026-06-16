package dev.omni.agent.application.model;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record AgentRunEvent(
        String id,
        String runId,
        int sequenceNo,
        String type,
        String message,
        Map<String, Object> payload,
        Instant createdAt
) {
    public AgentRunEvent {
        if (id == null || id.isBlank() || runId == null || runId.isBlank()
                || sequenceNo < 0 || type == null || type.isBlank()
                || message == null || createdAt == null) {
            throw new IllegalArgumentException("AgentRunEvent 状态无效");
        }
        id = id.trim();
        runId = runId.trim();
        type = type.trim();
        payload = payload == null ? Map.of() : Map.copyOf(payload);
    }

    public static AgentRunEvent create(
            String runId,
            int sequenceNo,
            String type,
            String message,
            Map<String, Object> payload,
            Instant now
    ) {
        return new AgentRunEvent(
                UUID.randomUUID().toString(),
                runId,
                sequenceNo,
                type,
                message,
                payload,
                now
        );
    }
}
