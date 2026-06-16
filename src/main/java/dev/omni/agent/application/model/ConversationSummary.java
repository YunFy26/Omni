package dev.omni.agent.application.model;

import java.time.Instant;

import dev.omni.agent.domain.model.Conversation;

public record ConversationSummary(
        String id,
        String title,
        boolean archived,
        int messageCount,
        Instant createdAt,
        Instant updatedAt,
        long version
) {
    public static ConversationSummary from(Conversation conversation) {
        return new ConversationSummary(
                conversation.id().value(),
                conversation.title(),
                conversation.archived(),
                conversation.messages().size(),
                conversation.createdAt(),
                conversation.updatedAt(),
                conversation.version()
        );
    }
}
