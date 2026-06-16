package dev.omni.agent.application;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import dev.omni.agent.application.exception.AgentExecutionException;
import dev.omni.agent.application.model.ChatResult;
import dev.omni.agent.application.model.AgentRun;
import dev.omni.agent.application.model.AgentRunEvent;
import dev.omni.agent.application.model.ToolExecutionResult;
import dev.omni.agent.application.model.ToolExecutionOutcome;
import dev.omni.agent.application.port.out.AgentRunRepository;
import dev.omni.agent.application.port.out.LanguageModel;
import dev.omni.agent.application.port.out.ModelRequest;
import dev.omni.agent.application.port.out.ToolCatalog;
import dev.omni.agent.application.port.out.ToolExecutionContext;
import dev.omni.agent.domain.model.Conversation;
import dev.omni.agent.domain.model.ToolCall;
import dev.omni.config.OmniProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class AgentEngine {

    static final String SYSTEM_PROMPT = """
            你是 Omni，一个教学型编程 Agent。
            你可以通过工具获取真实信息。需要工具时先调用工具，再根据工具结果回答。
            回答应准确、简洁，并明确说明工具执行失败的情况。
            """;

    private final LanguageModel languageModel;
    private final ToolCatalog toolCatalog;
    private final OmniProperties properties;
    private final Clock clock;
    private final AgentRunRepository runRepository;

    @Autowired
    public AgentEngine(
            LanguageModel languageModel,
            ToolCatalog toolCatalog,
            OmniProperties properties,
            Clock clock
    ) {
        this(languageModel, toolCatalog, properties, clock, NoopAgentRunRepository.INSTANCE);
    }

    public AgentEngine(
            LanguageModel languageModel,
            ToolCatalog toolCatalog,
            OmniProperties properties,
            Clock clock,
            AgentRunRepository runRepository
    ) {
        this.languageModel = languageModel;
        this.toolCatalog = toolCatalog;
        this.properties = properties;
        this.clock = clock;
        this.runRepository = runRepository;
    }

    public ChatResult chat(Conversation conversation, String userText) {
        return chat(conversation, "", userText);
    }

    public ChatResult chat(Conversation conversation, String runId, String userText) {
        conversation.addUserMessage(userText, now());
        event(runId, "user_message_appended", "User message appended");
        return runLoop(conversation, runId, 1);
    }

    public ChatResult resume(Conversation conversation, String runId) {
        return runLoop(conversation, runId, 1);
    }

    private ChatResult runLoop(Conversation conversation, String runId, int firstIteration) {
        List<ToolExecutionResult> allToolResults = new ArrayList<>();
        var toolDefinitions = toolCatalog.definitions();

        for (int iteration = firstIteration; iteration <= properties.maxIterations(); iteration++) {
            event(runId, "model_request_started", "Model request started", Map.of(
                    "iteration", iteration
            ));
            var response = languageModel.complete(new ModelRequest(
                    SYSTEM_PROMPT,
                    conversation.messages(),
                    toolDefinitions
            ));
            event(runId, "model_request_completed", "Model request completed", Map.of(
                    "iteration", iteration,
                    "toolCallCount", response.toolCalls().size()
            ));

            if (response.toolCalls().isEmpty()) {
                conversation.addAssistantMessage(response.text(), now());
                event(runId, "run_completed", "Run completed");
                return ChatResult.completed(response.text(), allToolResults, iteration);
            }

            conversation.addAssistantToolCalls(response.toolCalls(), now());
            for (ToolCall call : response.toolCalls()) {
                event(runId, "tool_call_requested", "Tool call requested", Map.of(
                        "toolCallId", call.id(),
                        "toolName", call.name()
                ));
                ToolExecutionOutcome outcome = toolCatalog.execute(
                        call,
                        new ToolExecutionContext(conversation.id(), runId)
                );
                ToolExecutionResult result = outcome.result();
                allToolResults.add(result);
                if (outcome.pendingApproval()) {
                    event(runId, "approval_requested", "Approval requested", Map.of(
                            "approvalId", outcome.approval().id(),
                            "toolCallId", call.id(),
                            "targetPath", outcome.approval().targetPath()
                    ));
                    return ChatResult.pendingApproval(allToolResults, iteration, outcome.approval());
                }
                conversation.addToolResult(
                        call.id(),
                        result.output(),
                        result.error(),
                        now()
                );
                event(runId, "tool_result_completed", "Tool result completed", Map.of(
                        "toolCallId", call.id(),
                        "toolName", call.name(),
                        "error", result.error()
                ));
            }
        }

        throw new AgentExecutionException(
                "Agent 已达到最大循环次数 " + properties.maxIterations() + "，已停止继续调用工具"
        );
    }

    private Instant now() {
        return Instant.now(clock);
    }

    private void event(String runId, String type, String message) {
        event(runId, type, message, Map.of());
    }

    private void event(String runId, String type, String message, Map<String, Object> payload) {
        if (runId == null || runId.isBlank()) {
            return;
        }
        runRepository.appendEvent(runId, type, message, payload);
    }

    private enum NoopAgentRunRepository implements AgentRunRepository {
        INSTANCE;

        @Override
        public void add(AgentRun run) {
        }

        @Override
        public Optional<AgentRun> findById(String runId) {
            return Optional.empty();
        }

        @Override
        public void update(AgentRun run) {
        }

        @Override
        public void appendEvent(String runId, String type, String message) {
        }

        @Override
        public void appendEvent(
                String runId,
                String type,
                String message,
                Map<String, Object> payload
        ) {
        }

        @Override
        public List<AgentRunEvent> events(String runId) {
            return List.of();
        }
    }
}
