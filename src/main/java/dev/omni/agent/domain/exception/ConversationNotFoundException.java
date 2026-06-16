package dev.omni.agent.domain.exception;

import dev.omni.agent.domain.model.ConversationId;

public class ConversationNotFoundException extends RuntimeException {

    public ConversationNotFoundException(ConversationId id) {
        super("对话不存在: " + id.value());
    }
}
