package dev.omni.agent.domain.model;

public record ToolCall(String id, String name, String arguments) {

    public ToolCall {
        id = id == null ? "" : id.trim();
        name = name == null ? "" : name.trim();
        arguments = arguments == null || arguments.isBlank() ? "{}" : arguments;
    }
}
