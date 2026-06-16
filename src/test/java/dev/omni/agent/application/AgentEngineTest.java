package dev.omni.agent.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.omni.agent.application.port.out.LanguageModel;
import dev.omni.agent.application.port.out.ModelResponse;
import dev.omni.agent.application.port.out.ToolCatalog;
import dev.omni.agent.domain.model.Conversation;
import dev.omni.agent.domain.model.ConversationId;
import dev.omni.agent.domain.model.MessageRole;
import dev.omni.agent.domain.model.ToolCall;
import dev.omni.agent.application.model.AgentRunStatus;
import dev.omni.agent.application.model.ApprovalRequestView;
import dev.omni.agent.application.model.ApprovalStatus;
import dev.omni.agent.application.model.ToolExecutionOutcome;
import dev.omni.agent.application.model.ToolExecutionResult;
import dev.omni.agent.application.port.out.ToolDefinition;
import dev.omni.agent.application.port.out.ToolExecutionContext;
import dev.omni.agent.infrastructure.tool.SpringToolCatalog;
import dev.omni.agent.infrastructure.tool.builtin.EchoTool;
import dev.omni.config.OmniProperties;
import org.junit.jupiter.api.Test;

class AgentEngineTest {

    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-06-09T12:00:00Z"),
            ZoneOffset.UTC
    );

    @Test
    void executesToolAndFeedsResultBackToModel() {
        Queue<ModelResponse> responses = new ArrayDeque<>(List.of(
                ModelResponse.toolCalls(List.of(
                        new ToolCall("call-1", "echo", "{\"message\":\"hello\"}")
                )),
                ModelResponse.text("工具返回了 hello")
        ));
        LanguageModel model = request -> responses.remove();
        var toolCatalog = new SpringToolCatalog(
                List.of(new EchoTool()),
                new ObjectMapper()
        );
        var engine = new AgentEngine(model, toolCatalog, properties(8), CLOCK);
        var conversation = Conversation.create(
                new ConversationId("conversation-1"),
                Instant.now(CLOCK)
        );

        var result = engine.chat(conversation, "请回显 hello");

        assertThat(result.assistantText()).isEqualTo("工具返回了 hello");
        assertThat(result.iterations()).isEqualTo(2);
        assertThat(result.toolResults()).singleElement()
                .satisfies(toolResult -> {
                    assertThat(toolResult.name()).isEqualTo("echo");
                    assertThat(toolResult.output()).isEqualTo("hello");
                    assertThat(toolResult.error()).isFalse();
                });
        assertThat(conversation.messages()).extracting(message -> message.role())
                .containsExactly(
                        MessageRole.USER,
                        MessageRole.ASSISTANT,
                        MessageRole.TOOL,
                        MessageRole.ASSISTANT
                );
    }

    @Test
    void pausesWhenAToolRequiresApproval() {
        LanguageModel model = request -> ModelResponse.toolCalls(List.of(
                new ToolCall("call-1", "propose_file_patch", "{}")
        ));
        ToolCatalog approvalTool = new ToolCatalog() {
            @Override
            public List<ToolDefinition> definitions() {
                return List.of();
            }

            @Override
            public ToolExecutionResult execute(ToolCall call) {
                throw new AssertionError("context-aware execute expected");
            }

            @Override
            public ToolExecutionOutcome execute(ToolCall call, ToolExecutionContext context) {
                var approval = new ApprovalRequestView(
                        "approval-1",
                        context.conversationId().value(),
                        context.runId(),
                        call.id(),
                        "README.md",
                        "@@ -1 +1 @@\n-old\n+new\n",
                        "test",
                        ApprovalStatus.PENDING,
                        "",
                        Instant.now(CLOCK),
                        null
                );
                return ToolExecutionOutcome.pendingApproval(
                        new ToolExecutionResult(call.id(), call.name(), "pending", false),
                        approval
                );
            }
        };
        var engine = new AgentEngine(model, approvalTool, properties(8), CLOCK);
        var conversation = Conversation.create(
                new ConversationId("conversation-1"),
                Instant.now(CLOCK)
        );

        var result = engine.chat(conversation, "run-1", "修改 README");

        assertThat(result.status()).isEqualTo(AgentRunStatus.PENDING_APPROVAL);
        assertThat(result.approval().id()).isEqualTo("approval-1");
        assertThat(conversation.messages()).extracting(message -> message.role())
                .containsExactly(MessageRole.USER, MessageRole.ASSISTANT);
    }

    static OmniProperties properties(int maxIterations) {
        return new OmniProperties(
                Path.of("."),
                false,
                maxIterations,
                new OmniProperties.Glm(
                        URI.create("https://example.com"),
                        "test-key",
                        "test-model",
                        Duration.ofSeconds(5)
                )
        );
    }
}
