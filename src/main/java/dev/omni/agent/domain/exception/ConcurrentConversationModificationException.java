package dev.omni.agent.domain.exception;

import dev.omni.agent.domain.model.ConversationId;

public class ConcurrentConversationModificationException extends RuntimeException {

    public ConcurrentConversationModificationException(
            ConversationId id,
            long expectedVersion,
            long actualVersion
    ) {
        super("对话已被并发修改: " + id.value()
                + "，期望版本 " + expectedVersion
                + "，实际版本 " + actualVersion);
    }
}
