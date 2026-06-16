package dev.omni.agent.application.model;

import java.util.List;

public record ChatResult(
        String assistantText,
        List<ToolExecutionResult> toolResults,
        int iterations,
        AgentRunStatus status,
        ApprovalRequestView approval
) {
    public ChatResult {
        toolResults = toolResults == null ? List.of() : List.copyOf(toolResults);
        status = status == null ? AgentRunStatus.COMPLETED : status;
    }

    public static ChatResult completed(
            String assistantText,
            List<ToolExecutionResult> toolResults,
            int iterations
    ) {
        return new ChatResult(
                assistantText,
                toolResults,
                iterations,
                AgentRunStatus.COMPLETED,
                null
        );
    }

    public static ChatResult pendingApproval(
            List<ToolExecutionResult> toolResults,
            int iterations,
            ApprovalRequestView approval
    ) {
        return new ChatResult(
                "",
                toolResults,
                iterations,
                AgentRunStatus.PENDING_APPROVAL,
                approval
        );
    }
}
