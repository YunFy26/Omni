package dev.omni.agent.application;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import dev.omni.agent.application.model.ChatResult;
import dev.omni.agent.application.model.ChatTurnResult;
import dev.omni.agent.application.model.ConversationSummary;
import dev.omni.agent.application.model.ConversationView;
import dev.omni.agent.application.model.AgentRun;
import dev.omni.agent.application.model.AgentRunStatus;
import dev.omni.agent.application.port.out.AgentRunRepository;
import dev.omni.agent.application.port.out.ConversationLock;
import dev.omni.agent.domain.exception.ConversationNotFoundException;
import dev.omni.agent.domain.model.Conversation;
import dev.omni.agent.domain.model.ConversationId;
import dev.omni.agent.domain.repository.ConversationRepository;
import org.springframework.stereotype.Service;

@Service
public class ConversationApplicationService {

    private final ConversationRepository repository;
    private final ConversationLock conversationLock;
    private final AgentEngine agentEngine;
    private final AgentRunRepository runRepository;
    private final Clock clock;

    public ConversationApplicationService(
            ConversationRepository repository,
            ConversationLock conversationLock,
            AgentEngine agentEngine,
            AgentRunRepository runRepository,
            Clock clock
    ) {
        this.repository = repository;
        this.conversationLock = conversationLock;
        this.agentEngine = agentEngine;
        this.runRepository = runRepository;
        this.clock = clock;
    }

    public ConversationView createConversation() {
        Conversation conversation = Conversation.create(
                ConversationId.generate(),
                Instant.now(clock)
        );
        repository.add(conversation);
        return ConversationView.from(conversation);
    }

    public ConversationView getConversation(String rawId) {
        return ConversationView.from(load(new ConversationId(rawId)));
    }

    public List<ConversationSummary> listConversations() {
        return repository.findAll().stream()
                .filter(conversation -> !conversation.archived())
                .sorted(Comparator.comparing(Conversation::updatedAt).reversed())
                .map(ConversationSummary::from)
                .toList();
    }

    public ChatTurnResult chat(String rawId, String message) {
        ConversationId id = new ConversationId(rawId);
        return conversationLock.withLock(id, () -> executeTurn(id, message));
    }

    public ConversationView resetConversation(String rawId) {
        ConversationId id = new ConversationId(rawId);
        return conversationLock.withLock(id, () -> {
            Conversation conversation = load(id);
            long expectedVersion = conversation.version();
            conversation.clear(Instant.now(clock));
            repository.update(conversation, expectedVersion);
            return ConversationView.from(conversation);
        });
    }

    public ConversationView renameConversation(String rawId, String title) {
        ConversationId id = new ConversationId(rawId);
        return conversationLock.withLock(id, () -> {
            Conversation conversation = load(id);
            long expectedVersion = conversation.version();
            conversation.rename(title, Instant.now(clock));
            repository.update(conversation, expectedVersion);
            return ConversationView.from(conversation);
        });
    }

    public ConversationView archiveConversation(String rawId) {
        ConversationId id = new ConversationId(rawId);
        return conversationLock.withLock(id, () -> {
            Conversation conversation = load(id);
            long expectedVersion = conversation.version();
            conversation.archive(Instant.now(clock));
            repository.update(conversation, expectedVersion);
            return ConversationView.from(conversation);
        });
    }

    private ChatTurnResult executeTurn(ConversationId id, String message) {
        Conversation conversation = load(id);
        long expectedVersion = conversation.version();
        AgentRun run = AgentRun.start(id, Instant.now(clock));
        runRepository.add(run);

        try {
            ChatResult result = agentEngine.chat(conversation, run.id(), message);
            repository.update(conversation, expectedVersion);
            runRepository.update(run.withStatus(result.status(), "", Instant.now(clock)));
            return new ChatTurnResult(run.id(), result, ConversationView.from(conversation));
        } catch (RuntimeException executionFailure) {
            persistFailedTurn(conversation, expectedVersion, executionFailure);
            runRepository.appendEvent(run.id(), "run_failed", "Run failed");
            runRepository.update(run.withStatus(
                    AgentRunStatus.FAILED,
                    executionFailure.getMessage(),
                    Instant.now(clock)
            ));
            throw executionFailure;
        }
    }

    private void persistFailedTurn(
            Conversation conversation,
            long expectedVersion,
            RuntimeException executionFailure
    ) {
        if (conversation.version() == expectedVersion) {
            return;
        }
        try {
            repository.update(conversation, expectedVersion);
        } catch (RuntimeException persistenceFailure) {
            persistenceFailure.addSuppressed(executionFailure);
            throw persistenceFailure;
        }
    }

    private Conversation load(ConversationId id) {
        return repository.findById(id)
                .orElseThrow(() -> new ConversationNotFoundException(id));
    }
}
