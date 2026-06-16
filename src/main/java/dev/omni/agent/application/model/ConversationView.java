package dev.omni.agent.application.model;

import java.time.Instant;
import java.util.List;

import dev.omni.agent.domain.model.Conversation;
import dev.omni.agent.domain.model.Message;

public record ConversationView(
        String id,
        String title,
        boolean archived,
        List<Message> messages,
        Instant createdAt,
        Instant updatedAt,
        long version
) {
    public ConversationView {
        messages = List.copyOf(messages);
    }

    public static ConversationView from(Conversation conversation) {
        return new ConversationView(
                conversation.id().value(),
                conversation.title(),
                conversation.archived(),
                conversation.messages(),
                conversation.createdAt(),
                conversation.updatedAt(),
                conversation.version()
        );
    }
}
