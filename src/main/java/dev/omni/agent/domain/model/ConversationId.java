package dev.omni.agent.domain.model;

import java.util.UUID;

public record ConversationId(String value) {

    public ConversationId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("conversationId 不能为空");
        }
        value = value.trim();
    }

    public static ConversationId generate() {
        return new ConversationId(UUID.randomUUID().toString());
    }
}
