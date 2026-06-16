package dev.omni.agent.infrastructure.tool;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.omni.agent.application.model.ToolExecutionOutcome;
import dev.omni.agent.application.model.ToolExecutionResult;
import dev.omni.agent.application.port.out.ToolCatalog;
import dev.omni.agent.application.port.out.ToolDefinition;
import dev.omni.agent.application.port.out.ToolExecutionContext;
import dev.omni.agent.domain.model.ToolCall;
import org.springframework.stereotype.Component;

@Component
public class SpringToolCatalog implements ToolCatalog {

    private static final TypeReference<Map<String, Object>> ARGUMENT_TYPE =
            new TypeReference<>() {
            };

    private final Map<String, AgentTool> tools;
    private final ObjectMapper objectMapper;

    public SpringToolCatalog(List<AgentTool> registeredTools, ObjectMapper objectMapper) {
        Map<String, AgentTool> byName = new LinkedHashMap<>();
        for (AgentTool tool : registeredTools) {
            AgentTool previous = byName.put(tool.name(), tool);
            if (previous != null) {
                throw new IllegalArgumentException("重复的工具名称: " + tool.name());
            }
        }
        this.tools = Map.copyOf(byName);
        this.objectMapper = objectMapper;
    }

    @Override
    public List<ToolDefinition> definitions() {
        return tools.values().stream()
                .sorted((left, right) -> left.name().compareTo(right.name()))
                .map(tool -> new ToolDefinition(
                        tool.name(),
                        tool.description(),
                        tool.readOnly(),
                        tool.parameterSchema()
                ))
                .toList();
    }

    @Override
    public ToolExecutionResult execute(ToolCall call) {
        return execute(call, ToolExecutionContext.empty()).result();
    }

    @Override
    public ToolExecutionOutcome execute(ToolCall call, ToolExecutionContext context) {
        AgentTool tool = tools.get(call.name());
        if (tool == null) {
            return ToolExecutionOutcome.completed(failure(call, "工具不存在: " + call.name()));
        }

        try {
            Map<String, Object> arguments = objectMapper.readValue(
                    call.arguments(),
                    ARGUMENT_TYPE
            );
            return tool.execute(call, Map.copyOf(arguments), context);
        } catch (Exception exception) {
            String detail = exception.getMessage() == null
                    ? exception.getClass().getSimpleName()
                    : exception.getMessage();
            return ToolExecutionOutcome.completed(failure(call, "工具执行失败: " + detail));
        }
    }

    private ToolExecutionResult failure(ToolCall call, String message) {
        return new ToolExecutionResult(call.id(), call.name(), message, true);
    }
}
