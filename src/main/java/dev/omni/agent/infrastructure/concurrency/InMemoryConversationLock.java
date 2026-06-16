package dev.omni.agent.infrastructure.concurrency;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

import dev.omni.agent.application.port.out.ConversationLock;
import dev.omni.agent.domain.model.ConversationId;
import org.springframework.stereotype.Component;

@Component
public class InMemoryConversationLock implements ConversationLock {

    private final ConcurrentMap<ConversationId, ReentrantLock> locks =
            new ConcurrentHashMap<>();

    @Override
    public <T> T withLock(ConversationId conversationId, Supplier<T> action) {
        ReentrantLock lock = locks.computeIfAbsent(
                conversationId,
                ignored -> new ReentrantLock(true)
        );
        lock.lock();
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }
}
