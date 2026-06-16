package dev.omni.agent.domain.exception;

import dev.omni.agent.domain.model.ConversationId;

public class ConversationAlreadyExistsException extends RuntimeException {

    public ConversationAlreadyExistsException(ConversationId id) {
        super("对话已存在: " + id.value());
    }
}
