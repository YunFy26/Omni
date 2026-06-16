package dev.omni.agent.application.model;

public record ToolExecutionResult(
        String callId,
        String name,
        String output,
        boolean error
) {
}
