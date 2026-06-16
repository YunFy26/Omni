package dev.omni.agent.api.rest;

import dev.omni.agent.application.ApprovalApplicationService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/approvals")
public class ApprovalController {

    private final ApprovalApplicationService approvalService;

    public ApprovalController(ApprovalApplicationService approvalService) {
        this.approvalService = approvalService;
    }

    @PostMapping("/{approvalId}/approve")
    public ConversationController.ChatResponse approve(
            @PathVariable String approvalId,
            @RequestBody(required = false) DecisionRequest request
    ) {
        return ConversationController.ChatResponse.from(
                approvalService.approve(approvalId, request == null ? "" : request.message())
        );
    }

    @PostMapping("/{approvalId}/reject")
    public ConversationController.ChatResponse reject(
            @PathVariable String approvalId,
            @RequestBody(required = false) DecisionRequest request
    ) {
        return ConversationController.ChatResponse.from(
                approvalService.reject(approvalId, request == null ? "" : request.message())
        );
    }

    public record DecisionRequest(String message) {
    }
}
