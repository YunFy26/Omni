package dev.omni.agent.application.port.out;

import dev.omni.agent.domain.model.ConversationId;

public record ToolExecutionContext(
        ConversationId conversationId,
        String runId
) {
    public static ToolExecutionContext empty() {
        return new ToolExecutionContext(null, "");
    }

    public boolean hasRun() {
        return conversationId != null && runId != null && !runId.isBlank();
    }
}
