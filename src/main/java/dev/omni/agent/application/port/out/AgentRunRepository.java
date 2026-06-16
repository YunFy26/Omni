package dev.omni.agent.application.port.out;

import java.util.List;
import java.util.Optional;

import dev.omni.agent.application.model.AgentRun;
import dev.omni.agent.application.model.AgentRunEvent;

public interface AgentRunRepository {

    void add(AgentRun run);

    Optional<AgentRun> findById(String runId);

    void update(AgentRun run);

    void appendEvent(String runId, String type, String message);

    void appendEvent(String runId, String type, String message, java.util.Map<String, Object> payload);

    List<AgentRunEvent> events(String runId);
}
