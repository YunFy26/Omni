package dev.omni.agent.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import dev.omni.agent.domain.exception.ConcurrentConversationModificationException;
import dev.omni.agent.domain.exception.ConversationAlreadyExistsException;
import dev.omni.agent.domain.exception.ConversationNotFoundException;
import dev.omni.agent.domain.model.Conversation;
import dev.omni.agent.domain.model.ConversationId;
import dev.omni.agent.domain.repository.ConversationRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("memory")
public class InMemoryConversationRepository implements ConversationRepository {

    private final ConcurrentMap<ConversationId, Conversation> conversations =
            new ConcurrentHashMap<>();

    @Override
    public void add(Conversation conversation) {
        Conversation previous = conversations.putIfAbsent(
                conversation.id(),
                conversation.copy()
        );
        if (previous != null) {
            throw new ConversationAlreadyExistsException(conversation.id());
        }
    }

    @Override
    public List<Conversation> findAll() {
        return conversations.values().stream()
                .filter(conversation -> !conversation.archived())
                .map(Conversation::copy)
                .toList();
    }

    @Override
    public Optional<Conversation> findById(ConversationId id) {
        return Optional.ofNullable(conversations.get(id))
                .map(Conversation::copy);
    }

    @Override
    public void update(Conversation conversation, long expectedVersion) {
        conversations.compute(conversation.id(), (id, stored) -> {
            if (stored == null) {
                throw new ConversationNotFoundException(id);
            }
            if (stored.version() != expectedVersion) {
                throw new ConcurrentConversationModificationException(
                        id,
                        expectedVersion,
                        stored.version()
                );
            }
            return conversation.copy();
        });
    }
}
