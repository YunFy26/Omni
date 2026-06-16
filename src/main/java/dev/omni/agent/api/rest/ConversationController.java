package dev.omni.agent.api.rest;

import java.time.Instant;
import java.util.List;

import dev.omni.agent.application.ConversationApplicationService;
import dev.omni.agent.application.model.ChatTurnResult;
import dev.omni.agent.application.model.ConversationSummary;
import dev.omni.agent.application.model.ConversationView;
import dev.omni.agent.application.model.ToolExecutionResult;
import dev.omni.agent.domain.model.Message;
import dev.omni.agent.domain.model.ToolCall;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/conversations")
public class ConversationController {

    private final ConversationApplicationService conversationService;

    public ConversationController(ConversationApplicationService conversationService) {
        this.conversationService = conversationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConversationResponse create() {
        return ConversationResponse.from(conversationService.createConversation());
    }

    @GetMapping
    public List<ConversationSummaryResponse> list() {
        return conversationService.listConversations().stream()
                .map(ConversationSummaryResponse::from)
                .toList();
    }

    @GetMapping("/{conversationId}")
    public ConversationResponse get(@PathVariable String conversationId) {
        return ConversationResponse.from(
                conversationService.getConversation(conversationId)
        );
    }

    @PatchMapping("/{conversationId}")
    public ConversationResponse rename(
            @PathVariable String conversationId,
            @Valid @RequestBody RenameConversationRequest request
    ) {
        return ConversationResponse.from(
                conversationService.renameConversation(conversationId, request.title())
        );
    }

    @PostMapping("/{conversationId}/archive")
    public ConversationResponse archive(@PathVariable String conversationId) {
        return ConversationResponse.from(
                conversationService.archiveConversation(conversationId)
        );
    }

    @PostMapping("/{conversationId}/turns")
    public ChatResponse chat(
            @PathVariable String conversationId,
            @Valid @RequestBody ChatRequest request
    ) {
        return ChatResponse.from(
                conversationService.chat(conversationId, request.message())
        );
    }

    @DeleteMapping("/{conversationId}/messages")
    public ConversationResponse reset(@PathVariable String conversationId) {
        return ConversationResponse.from(
                conversationService.resetConversation(conversationId)
        );
    }

    public record ChatRequest(
            @NotBlank(message = "消息不能为空") String message
    ) {
    }

    public record RenameConversationRequest(
            @NotBlank(message = "会话标题不能为空") String title
    ) {
    }

    public record ChatResponse(
            String runId,
            String status,
            ApprovalResponse approval,
            String text,
            List<ToolExecutionResult> toolResults,
            int iterations,
            ConversationResponse conversation
    ) {
        static ChatResponse from(ChatTurnResult turn) {
            return new ChatResponse(
                    turn.runId(),
                    turn.result().status().name(),
                    ApprovalResponse.from(turn.result().approval()),
                    turn.result().assistantText(),
                    turn.result().toolResults(),
                    turn.result().iterations(),
                    ConversationResponse.from(turn.conversation())
            );
        }
    }

    public record ApprovalResponse(
            String id,
            String conversationId,
            String runId,
            String toolCallId,
            String targetPath,
            String unifiedDiff,
            String reason,
            String status,
            Instant createdAt,
            Instant decidedAt
    ) {
        static ApprovalResponse from(dev.omni.agent.application.model.ApprovalRequestView approval) {
            if (approval == null) {
                return null;
            }
            return new ApprovalResponse(
                    approval.id(),
                    approval.conversationId(),
                    approval.runId(),
                    approval.toolCallId(),
                    approval.targetPath(),
                    approval.unifiedDiff(),
                    approval.reason(),
                    approval.status().name(),
                    approval.createdAt(),
                    approval.decidedAt()
            );
        }
    }

    public record ConversationResponse(
            String id,
            String title,
            boolean archived,
            List<MessageResponse> messages,
            int messageCount,
            Instant createdAt,
            Instant updatedAt,
            long version
    ) {
        static ConversationResponse from(ConversationView view) {
            List<MessageResponse> messages = view.messages().stream()
                    .map(MessageResponse::from)
                    .toList();
            return new ConversationResponse(
                    view.id(),
                    view.title(),
                    view.archived(),
                    messages,
                    messages.size(),
                    view.createdAt(),
                    view.updatedAt(),
                    view.version()
            );
        }
    }

    public record ConversationSummaryResponse(
            String id,
            String title,
            boolean archived,
            int messageCount,
            Instant createdAt,
            Instant updatedAt,
            long version
    ) {
        static ConversationSummaryResponse from(ConversationSummary summary) {
            return new ConversationSummaryResponse(
                    summary.id(),
                    summary.title(),
                    summary.archived(),
                    summary.messageCount(),
                    summary.createdAt(),
                    summary.updatedAt(),
                    summary.version()
            );
        }
    }

    public record MessageResponse(
            String id,
            String role,
            String text,
            List<ToolCall> toolCalls,
            String toolCallId,
            boolean toolError,
            Instant createdAt
    ) {
        static MessageResponse from(Message message) {
            return new MessageResponse(
                    message.id().value(),
                    message.role().wireName(),
                    message.text(),
                    message.toolCalls(),
                    message.toolCallId(),
                    message.toolError(),
                    message.createdAt()
            );
        }
    }
}
