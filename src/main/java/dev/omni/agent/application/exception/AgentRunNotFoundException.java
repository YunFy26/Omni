package dev.omni.agent.application.exception;

public class AgentRunNotFoundException extends RuntimeException {

    public AgentRunNotFoundException(String runId) {
        super("Agent run 不存在: " + runId);
    }
}
