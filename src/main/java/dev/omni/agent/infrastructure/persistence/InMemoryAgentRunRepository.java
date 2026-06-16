package dev.omni.agent.infrastructure.persistence;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import dev.omni.agent.application.model.AgentRun;
import dev.omni.agent.application.model.AgentRunEvent;
import dev.omni.agent.application.port.out.AgentRunRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("memory")
public class InMemoryAgentRunRepository implements AgentRunRepository {

    private final ConcurrentMap<String, AgentRun> runs = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, List<AgentRunEvent>> events = new ConcurrentHashMap<>();
    private final Clock clock;

    public InMemoryAgentRunRepository(Clock clock) {
        this.clock = clock;
    }

    public InMemoryAgentRunRepository() {
        this(Clock.systemUTC());
    }

    @Override
    public void add(AgentRun run) {
        runs.put(run.id(), run);
    }

    @Override
    public Optional<AgentRun> findById(String runId) {
        return Optional.ofNullable(runs.get(runId));
    }

    @Override
    public void update(AgentRun run) {
        runs.put(run.id(), run);
    }

    @Override
    public void appendEvent(String runId, String type, String message) {
        appendEvent(runId, type, message, Map.of());
    }

    @Override
    public synchronized void appendEvent(
            String runId,
            String type,
            String message,
            Map<String, Object> payload
    ) {
        List<AgentRunEvent> current = events.getOrDefault(runId, List.of());
        AgentRunEvent event = AgentRunEvent.create(
                runId,
                current.size(),
                type,
                message,
                payload,
                Instant.now(clock)
        );
        events.put(runId, java.util.stream.Stream.concat(current.stream(), java.util.stream.Stream.of(event))
                .toList());
    }

    @Override
    public List<AgentRunEvent> events(String runId) {
        return events.getOrDefault(runId, List.of()).stream()
                .sorted(Comparator.comparingInt(AgentRunEvent::sequenceNo))
                .toList();
    }
}
