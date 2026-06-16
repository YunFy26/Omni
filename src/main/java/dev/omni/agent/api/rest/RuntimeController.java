package dev.omni.agent.api.rest;

import java.util.List;
import java.util.Map;

import dev.omni.agent.application.port.out.ToolCatalog;
import dev.omni.config.OmniProperties;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class RuntimeController {

    private final ToolCatalog toolCatalog;
    private final OmniProperties properties;
    private final Environment environment;

    public RuntimeController(ToolCatalog toolCatalog, OmniProperties properties, Environment environment) {
        this.toolCatalog = toolCatalog;
        this.properties = properties;
        this.environment = environment;
    }

    @GetMapping("/tools")
    public List<ToolResponse> tools() {
        return toolCatalog.definitions().stream()
                .map(tool -> new ToolResponse(
                        tool.name(),
                        tool.description(),
                        tool.readOnly(),
                        tool.parameterSchema()
                ))
                .toList();
    }

    @GetMapping("/config")
    public ConfigResponse config() {
        return new ConfigResponse(
                properties.rootDir().toString(),
                properties.allowWrites(),
                properties.maxIterations(),
                properties.glm().baseUrl().toString(),
                properties.glm().model(),
                properties.glm().configured(),
                persistence()
        );
    }

    private String persistence() {
        return List.of(environment.getActiveProfiles()).contains("memory") ? "memory" : "mysql";
    }

    public record ToolResponse(
            String name,
            String description,
            boolean readOnly,
            Map<String, Object> schema
    ) {
    }

    public record ConfigResponse(
            String rootDir,
            boolean allowWrites,
            int maxIterations,
            String baseUrl,
            String model,
            boolean apiKeyConfigured,
            String persistence
    ) {
    }
}
