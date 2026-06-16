package dev.omni.agent.application.model;

public record ChatTurnResult(
        String runId,
        ChatResult result,
        ConversationView conversation
) {
}
