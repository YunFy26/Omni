package dev.omni.agent.application.port.out;

import java.util.function.Supplier;

import dev.omni.agent.domain.model.ConversationId;

public interface ConversationLock {

    <T> T withLock(ConversationId conversationId, Supplier<T> action);
}
