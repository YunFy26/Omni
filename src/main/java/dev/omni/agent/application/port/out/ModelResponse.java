package dev.omni.agent.application.port.out;

import java.util.List;

import dev.omni.agent.domain.model.ToolCall;

public record ModelResponse(String text, List<ToolCall> toolCalls) {

    public ModelResponse {
        text = text == null ? "" : text;
        toolCalls = toolCalls == null ? List.of() : List.copyOf(toolCalls);
    }

    public static ModelResponse text(String text) {
        return new ModelResponse(text, List.of());
    }

    public static ModelResponse toolCalls(List<ToolCall> calls) {
        return new ModelResponse("", calls);
    }
}
