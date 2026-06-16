package dev.omni.agent.application;

import java.util.List;

import dev.omni.agent.application.exception.AgentRunNotFoundException;
import dev.omni.agent.application.model.AgentRun;
import dev.omni.agent.application.model.AgentRunEvent;
import dev.omni.agent.application.port.out.AgentRunRepository;
import org.springframework.stereotype.Service;

@Service
public class RunApplicationService {

    private final AgentRunRepository runRepository;

    public RunApplicationService(AgentRunRepository runRepository) {
        this.runRepository = runRepository;
    }

    public AgentRun getRun(String runId) {
        return runRepository.findById(runId)
                .orElseThrow(() -> new AgentRunNotFoundException(runId));
    }

    public List<AgentRunEvent> events(String runId) {
        getRun(runId);
        return runRepository.events(runId);
    }
}
