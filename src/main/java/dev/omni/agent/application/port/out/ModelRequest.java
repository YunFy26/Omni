package dev.omni.agent.application.port.out;

import java.util.List;

import dev.omni.agent.domain.model.Message;

public record ModelRequest(
        String systemPrompt,
        List<Message> messages,
        List<ToolDefinition> tools
) {
    public ModelRequest {
        messages = messages == null ? List.of() : List.copyOf(messages);
        tools = tools == null ? List.of() : List.copyOf(tools);
    }
}
