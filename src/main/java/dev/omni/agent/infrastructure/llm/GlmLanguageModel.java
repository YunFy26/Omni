package dev.omni.agent.infrastructure.llm;

import java.net.URI;
import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.omni.agent.application.exception.ModelInvocationException;
import dev.omni.agent.application.port.out.LanguageModel;
import dev.omni.agent.application.port.out.ModelRequest;
import dev.omni.agent.application.port.out.ModelResponse;
import dev.omni.agent.application.port.out.ToolDefinition;
import dev.omni.agent.domain.model.Message;
import dev.omni.agent.domain.model.MessageRole;
import dev.omni.agent.domain.model.ToolCall;
import dev.omni.config.OmniProperties;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Component
public class GlmLanguageModel implements LanguageModel {

    private final RestClient restClient;
    private final URI completionEndpoint;
    private final ObjectMapper objectMapper;
    private final OmniProperties properties;

    public GlmLanguageModel(
            RestClient.Builder builder,
            ObjectMapper objectMapper,
            OmniProperties properties
    ) {
        this.objectMapper = objectMapper;
        this.properties = properties;

        var timeout = properties.glm().timeout();
        var httpClient = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .build();
        var requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(timeout);

        this.restClient = builder.requestFactory(requestFactory).build();
        this.completionEndpoint = URI.create(
                stripTrailingSlash(properties.glm().baseUrl().toString())
                        + "/chat/completions"
        );
    }

    @Override
    public ModelResponse complete(ModelRequest request) {
        if (!properties.glm().configured()) {
            throw new ModelInvocationException(
                    "尚未配置 GLM API Key，请设置 OMNI_GLM_API_KEY"
            );
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", properties.glm().model());
        body.put("messages", toProviderMessages(request));
        if (!request.tools().isEmpty()) {
            body.put("tools", toProviderTools(request.tools()));
        }

        try {
            JsonNode response = restClient.post()
                    .uri(completionEndpoint)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + properties.glm().apiKey())
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            return parseResponse(response);
        } catch (RestClientResponseException exception) {
            throw new ModelInvocationException(
                    "GLM 请求失败（HTTP "
                            + exception.getStatusCode().value()
                            + "）: "
                            + exception.getResponseBodyAsString(),
                    exception
            );
        } catch (ModelInvocationException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new ModelInvocationException(
                    "GLM 请求失败: " + exception.getMessage(),
                    exception
            );
        }
    }

    private List<Map<String, Object>> toProviderMessages(ModelRequest request) {
        List<Map<String, Object>> messages = new ArrayList<>();

        if (request.systemPrompt() != null && !request.systemPrompt().isBlank()) {
            messages.add(Map.of(
                    "role", "system",
                    "content", request.systemPrompt()
            ));
        }

        for (Message message : request.messages()) {
            Map<String, Object> providerMessage = new LinkedHashMap<>();
            providerMessage.put("role", message.role().wireName());

            if (message.role() == MessageRole.TOOL) {
                providerMessage.put("content", message.text());
                providerMessage.put("tool_call_id", message.toolCallId());
            } else if (!message.toolCalls().isEmpty()) {
                providerMessage.put("content", message.text());
                providerMessage.put(
                        "tool_calls",
                        message.toolCalls().stream()
                                .map(this::toProviderToolCall)
                                .toList()
                );
            } else {
                providerMessage.put("content", message.text());
            }
            messages.add(providerMessage);
        }

        return messages;
    }

    private Map<String, Object> toProviderToolCall(ToolCall call) {
        return Map.of(
                "id", call.id(),
                "type", "function",
                "function", Map.of(
                        "name", call.name(),
                        "arguments", call.arguments()
                )
        );
    }

    private List<Map<String, Object>> toProviderTools(List<ToolDefinition> tools) {
        return tools.stream()
                .map(tool -> Map.<String, Object>of(
                        "type", "function",
                        "function", Map.of(
                                "name", tool.name(),
                                "description", tool.description(),
                                "parameters", tool.parameterSchema()
                        )
                ))
                .toList();
    }

    private ModelResponse parseResponse(JsonNode response) {
        JsonNode choices = response == null ? null : response.path("choices");
        if (choices == null || !choices.isArray() || choices.isEmpty()) {
            throw new ModelInvocationException("GLM 返回了空响应");
        }

        JsonNode message = choices.get(0).path("message");
        JsonNode providerToolCalls = message.path("tool_calls");
        if (providerToolCalls.isArray() && !providerToolCalls.isEmpty()) {
            List<ToolCall> calls = new ArrayList<>();
            for (JsonNode item : providerToolCalls) {
                JsonNode function = item.path("function");
                calls.add(new ToolCall(
                        item.path("id").asText(),
                        function.path("name").asText(),
                        normalizeArguments(function.path("arguments"))
                ));
            }
            return ModelResponse.toolCalls(calls);
        }

        return ModelResponse.text(message.path("content").asText(""));
    }

    private String normalizeArguments(JsonNode arguments) {
        if (arguments == null || arguments.isMissingNode() || arguments.isNull()) {
            return "{}";
        }
        if (arguments.isTextual()) {
            return arguments.asText("{}");
        }
        try {
            return objectMapper.writeValueAsString(arguments);
        } catch (Exception exception) {
            throw new ModelInvocationException("无法解析模型返回的工具参数", exception);
        }
    }

    private static String stripTrailingSlash(String value) {
        return value.endsWith("/")
                ? value.substring(0, value.length() - 1)
                : value;
    }
}
