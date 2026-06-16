package dev.omni.agent.application.port.out;

import java.util.List;

import dev.omni.agent.application.model.ToolExecutionResult;
import dev.omni.agent.application.model.ToolExecutionOutcome;
import dev.omni.agent.domain.model.ToolCall;

public interface ToolCatalog {

    List<ToolDefinition> definitions();

    ToolExecutionResult execute(ToolCall call);

    default ToolExecutionOutcome execute(ToolCall call, ToolExecutionContext context) {
        return ToolExecutionOutcome.completed(execute(call));
    }
}
