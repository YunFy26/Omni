package dev.omni.agent.application;

import java.time.Clock;
import java.time.Instant;

import dev.omni.agent.application.exception.AgentRunNotFoundException;
import dev.omni.agent.application.exception.ApprovalRequestNotFoundException;
import dev.omni.agent.application.model.AgentRun;
import dev.omni.agent.application.model.AgentRunStatus;
import dev.omni.agent.application.model.ApprovalRequest;
import dev.omni.agent.application.model.ApprovalStatus;
import dev.omni.agent.application.model.ChatResult;
import dev.omni.agent.application.model.ChatTurnResult;
import dev.omni.agent.application.model.ConversationView;
import dev.omni.agent.application.port.out.AgentRunRepository;
import dev.omni.agent.application.port.out.ApprovalRequestRepository;
import dev.omni.agent.application.port.out.ConversationLock;
import dev.omni.agent.application.port.out.WorkspacePatchApplier;
import dev.omni.agent.domain.exception.ConversationNotFoundException;
import dev.omni.agent.domain.model.Conversation;
import dev.omni.agent.domain.model.ConversationId;
import dev.omni.agent.domain.repository.ConversationRepository;
import org.springframework.stereotype.Service;

@Service
public class ApprovalApplicationService {

    private final ApprovalRequestRepository approvalRepository;
    private final ConversationRepository conversationRepository;
    private final ConversationLock conversationLock;
    private final AgentRunRepository runRepository;
    private final AgentEngine agentEngine;
    private final WorkspacePatchApplier patchApplier;
    private final Clock clock;

    public ApprovalApplicationService(
            ApprovalRequestRepository approvalRepository,
            ConversationRepository conversationRepository,
            ConversationLock conversationLock,
            AgentRunRepository runRepository,
            AgentEngine agentEngine,
            WorkspacePatchApplier patchApplier,
            Clock clock
    ) {
        this.approvalRepository = approvalRepository;
        this.conversationRepository = conversationRepository;
        this.conversationLock = conversationLock;
        this.runRepository = runRepository;
        this.agentEngine = agentEngine;
        this.patchApplier = patchApplier;
        this.clock = clock;
    }

    public ChatTurnResult approve(String approvalId, String message) {
        ApprovalRequest approval = loadApproval(approvalId);
        ensurePending(approval);
        return conversationLock.withLock(
                approval.conversationId(),
                () -> approveLocked(approval, message)
        );
    }

    public ChatTurnResult reject(String approvalId, String message) {
        ApprovalRequest approval = loadApproval(approvalId);
        ensurePending(approval);
        return conversationLock.withLock(
                approval.conversationId(),
                () -> rejectLocked(approval, message)
        );
    }

    private ChatTurnResult approveLocked(ApprovalRequest approval, String message) {
        Conversation conversation = loadConversation(approval.conversationId());
        long expectedVersion = conversation.version();
        AgentRun run = loadRun(approval.runId());

        try {
            ApprovalRequest approved = approval.approve(message, now());
            approvalRepository.update(approved);
            runRepository.appendEvent(run.id(), "approval_approved", "Approval approved");

            String patchResult = patchApplier.apply(approval.targetPath(), approval.unifiedDiff());
            runRepository.appendEvent(run.id(), "patch_applied", patchResult);
            conversation.addToolResult(approval.toolCallId(), patchResult, false, now());
            runRepository.appendEvent(run.id(), "tool_result_completed", "Tool result completed");

            ChatResult result = agentEngine.resume(conversation, run.id());
            conversationRepository.update(conversation, expectedVersion);
            runRepository.update(run.withStatus(result.status(), "", now()));
            return new ChatTurnResult(run.id(), result, ConversationView.from(conversation));
        } catch (RuntimeException failure) {
            persistFailedResume(conversation, expectedVersion, run, failure);
            throw failure;
        }
    }

    private ChatTurnResult rejectLocked(ApprovalRequest approval, String message) {
        Conversation conversation = loadConversation(approval.conversationId());
        long expectedVersion = conversation.version();
        AgentRun run = loadRun(approval.runId());

        try {
            ApprovalRequest rejected = approval.reject(message, now());
            approvalRepository.update(rejected);
            runRepository.appendEvent(run.id(), "approval_rejected", "Approval rejected");

            String output = "用户拒绝修改" + (message == null || message.isBlank() ? "" : ": " + message);
            conversation.addToolResult(approval.toolCallId(), output, false, now());
            runRepository.appendEvent(run.id(), "tool_result_completed", "Tool result completed");

            ChatResult result = agentEngine.resume(conversation, run.id());
            conversationRepository.update(conversation, expectedVersion);
            runRepository.update(run.withStatus(result.status(), "", now()));
            return new ChatTurnResult(run.id(), result, ConversationView.from(conversation));
        } catch (RuntimeException failure) {
            persistFailedResume(conversation, expectedVersion, run, failure);
            throw failure;
        }
    }

    private void persistFailedResume(
            Conversation conversation,
            long expectedVersion,
            AgentRun run,
            RuntimeException failure
    ) {
        if (conversation.version() != expectedVersion) {
            conversationRepository.update(conversation, expectedVersion);
        }
        runRepository.appendEvent(run.id(), "run_failed", "Run failed");
        runRepository.update(run.withStatus(
                AgentRunStatus.FAILED,
                failure.getMessage(),
                now()
        ));
    }

    private ApprovalRequest loadApproval(String approvalId) {
        return approvalRepository.findById(approvalId)
                .orElseThrow(() -> new ApprovalRequestNotFoundException(approvalId));
    }

    private void ensurePending(ApprovalRequest approval) {
        if (approval.status() != ApprovalStatus.PENDING) {
            throw new IllegalStateException("审批请求已经处理");
        }
    }

    private Conversation loadConversation(ConversationId id) {
        return conversationRepository.findById(id)
                .orElseThrow(() -> new ConversationNotFoundException(id));
    }

    private AgentRun loadRun(String runId) {
        return runRepository.findById(runId)
                .orElseThrow(() -> new AgentRunNotFoundException(runId));
    }

    private Instant now() {
        return Instant.now(clock);
    }
}
