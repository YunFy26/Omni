package dev.omni.agent.api.rest;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import dev.omni.agent.application.RunApplicationService;
import dev.omni.agent.application.model.AgentRun;
import dev.omni.agent.application.model.AgentRunEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/runs")
public class RunController {

    private final RunApplicationService runService;

    public RunController(RunApplicationService runService) {
        this.runService = runService;
    }

    @GetMapping("/{runId}")
    public RunResponse get(@PathVariable String runId) {
        return RunResponse.from(runService.getRun(runId));
    }

    @GetMapping("/{runId}/events")
    public List<RunEventResponse> events(@PathVariable String runId) {
        return runService.events(runId).stream()
                .map(RunEventResponse::from)
                .toList();
    }

    public record RunResponse(
            String id,
            String conversationId,
            String status,
            String errorMessage,
            Instant createdAt,
            Instant updatedAt,
            Instant completedAt
    ) {
        static RunResponse from(AgentRun run) {
            return new RunResponse(
                    run.id(),
                    run.conversationId().value(),
                    run.status().name(),
                    run.errorMessage(),
                    run.createdAt(),
                    run.updatedAt(),
                    run.completedAt()
            );
        }
    }

    public record RunEventResponse(
            String id,
            String runId,
            int sequenceNo,
            String type,
            String message,
            Map<String, Object> payload,
            Instant createdAt
    ) {
        static RunEventResponse from(AgentRunEvent event) {
            return new RunEventResponse(
                    event.id(),
                    event.runId(),
                    event.sequenceNo(),
                    event.type(),
                    event.message(),
                    event.payload(),
                    event.createdAt()
            );
        }
    }
}
