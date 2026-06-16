package dev.omni.agent.application.model;

public record ToolExecutionOutcome(
        ToolExecutionResult result,
        ApprovalRequestView approval
) {
    public ToolExecutionOutcome {
        if (result == null) {
            throw new IllegalArgumentException("工具执行结果不能为空");
        }
    }

    public static ToolExecutionOutcome completed(ToolExecutionResult result) {
        return new ToolExecutionOutcome(result, null);
    }

    public static ToolExecutionOutcome pendingApproval(
            ToolExecutionResult result,
            ApprovalRequestView approval
    ) {
        if (approval == null) {
            throw new IllegalArgumentException("审批信息不能为空");
        }
        return new ToolExecutionOutcome(result, approval);
    }

    public boolean pendingApproval() {
        return approval != null;
    }
}
