package dev.omni.agent.application.exception;

public class ApprovalRequestNotFoundException extends RuntimeException {

    public ApprovalRequestNotFoundException(String approvalId) {
        super("审批请求不存在: " + approvalId);
    }
}
