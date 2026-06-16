package dev.omni.agent.domain.repository;

import java.util.List;
import java.util.Optional;

import dev.omni.agent.domain.model.Conversation;
import dev.omni.agent.domain.model.ConversationId;

public interface ConversationRepository {

    void add(Conversation conversation);

    List<Conversation> findAll();

    Optional<Conversation> findById(ConversationId id);

    void update(Conversation conversation, long expectedVersion);
}
