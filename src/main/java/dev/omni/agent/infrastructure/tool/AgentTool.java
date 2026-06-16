package dev.omni.agent.infrastructure.tool;

import java.util.Map;

import dev.omni.agent.application.model.ToolExecutionOutcome;
import dev.omni.agent.application.model.ToolExecutionResult;
import dev.omni.agent.application.port.out.ToolExecutionContext;
import dev.omni.agent.domain.model.ToolCall;

public interface AgentTool {

    String name();

    String description();

    Map<String, Object> parameterSchema();

    boolean readOnly();

    String execute(Map<String, Object> arguments) throws Exception;

    default ToolExecutionOutcome execute(
            ToolCall call,
            Map<String, Object> arguments,
            ToolExecutionContext context
    ) throws Exception {
        return ToolExecutionOutcome.completed(new ToolExecutionResult(
                call.id(),
                call.name(),
                execute(arguments),
                false
        ));
    }
}
