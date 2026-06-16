package dev.omni.agent.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import dev.omni.agent.domain.exception.ConcurrentConversationModificationException;
import dev.omni.agent.domain.model.Conversation;
import dev.omni.agent.domain.model.ConversationId;
import org.junit.jupiter.api.Test;

class InMemoryConversationRepositoryTest {

    @Test
    void rejectsAStaleAggregateVersion() {
        var repository = new InMemoryConversationRepository();
        var id = new ConversationId("conversation-1");
        var now = Instant.parse("2026-06-09T12:00:00Z");
        var firstCopy = Conversation.create(id, now);
        repository.add(firstCopy);
        var staleCopy = repository.findById(id).orElseThrow();

        firstCopy.addUserMessage("first", now.plusSeconds(1));
        repository.update(firstCopy, 0);
        staleCopy.addUserMessage("stale", now.plusSeconds(2));

        assertThatThrownBy(() -> repository.update(staleCopy, 0))
                .isInstanceOf(ConcurrentConversationModificationException.class);
    }

    @Test
    void returnsDefensiveCopiesWhenListingConversations() {
        var repository = new InMemoryConversationRepository();
        var id = new ConversationId("conversation-1");
        var now = Instant.parse("2026-06-09T12:00:00Z");
        var conversation = Conversation.create(id, now);
        repository.add(conversation);

        Conversation listed = repository.findAll().get(0);
        listed.addUserMessage("local mutation", now.plusSeconds(1));

        assertThat(repository.findById(id).orElseThrow().messages()).isEmpty();
    }
}
