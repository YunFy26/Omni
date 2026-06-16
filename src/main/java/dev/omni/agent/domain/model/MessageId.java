package dev.omni.agent.domain.model;

import java.util.UUID;

public record MessageId(String value) {

    public MessageId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("messageId 不能为空");
        }
        value = value.trim();
    }

    public static MessageId generate() {
        return new MessageId(UUID.randomUUID().toString());
    }
}
