package dev.omni.agent.application.port.out;

import java.util.Map;

public record ToolDefinition(
        String name,
        String description,
        boolean readOnly,
        Map<String, Object> parameterSchema
) {
    public ToolDefinition {
        parameterSchema = parameterSchema == null ? Map.of() : Map.copyOf(parameterSchema);
    }
}
