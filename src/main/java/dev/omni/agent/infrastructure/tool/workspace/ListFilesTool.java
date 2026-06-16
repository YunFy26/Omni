package dev.omni.agent.infrastructure.tool.workspace;

import java.util.Map;

import dev.omni.agent.infrastructure.tool.AgentTool;
import dev.omni.agent.infrastructure.workspace.WorkspaceFiles;
import org.springframework.stereotype.Component;

@Component
public class ListFilesTool implements AgentTool {

    private final WorkspaceFiles workspaceFiles;

    public ListFilesTool(WorkspaceFiles workspaceFiles) {
        this.workspaceFiles = workspaceFiles;
    }

    @Override
    public String name() {
        return "list_files";
    }

    @Override
    public String description() {
        return "列出工作区内的文件和目录，路径必须位于 OMNI_ROOT_DIR 内。";
    }

    @Override
    public Map<String, Object> parameterSchema() {
        return Map.of(
                "type", "object",
                "properties", Map.of(
                        "path", Map.of("type", "string", "description", "相对工作区的目录路径，默认 ."),
                        "maxDepth", Map.of("type", "integer", "minimum", 1, "maximum", 8)
                )
        );
    }

    @Override
    public boolean readOnly() {
        return true;
    }

    @Override
    public String execute(Map<String, Object> arguments) throws Exception {
        String path = string(arguments, "path", ".");
        int maxDepth = integer(arguments, "maxDepth", 2);
        return workspaceFiles.listFiles(path, maxDepth);
    }

    private String string(Map<String, Object> arguments, String key, String defaultValue) {
        Object value = arguments.get(key);
        return value instanceof String text && !text.isBlank() ? text : defaultValue;
    }

    private int integer(Map<String, Object> arguments, String key, int defaultValue) {
        Object value = arguments.get(key);
        return value instanceof Number number ? number.intValue() : defaultValue;
    }
}
