package dev.omni.agent.infrastructure.tool.builtin;

import java.util.List;
import java.util.Map;

import dev.omni.agent.infrastructure.tool.AgentTool;
import org.springframework.stereotype.Component;

@Component
public class EchoTool implements AgentTool {

    @Override
    public String name() {
        return "echo";
    }

    @Override
    public String description() {
        return "原样返回传入的消息，用于验证工具参数和调用链路。";
    }

    @Override
    public Map<String, Object> parameterSchema() {
        return Map.of(
                "type", "object",
                "properties", Map.of(
                        "message", Map.of(
                                "type", "string",
                                "description", "需要原样返回的文本"
                        )
                ),
                "required", List.of("message"),
                "additionalProperties", false
        );
    }

    @Override
    public boolean readOnly() {
        return true;
    }

    @Override
    public String execute(Map<String, Object> arguments) {
        Object rawMessage = arguments.get("message");
        String message = rawMessage instanceof String value ? value : "";
        if (message.isBlank()) {
            throw new IllegalArgumentException("message 不能为空");
        }
        return message;
    }
}
