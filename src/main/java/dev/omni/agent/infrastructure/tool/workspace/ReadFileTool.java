package dev.omni.agent.infrastructure.tool.workspace;

import java.util.Map;

import dev.omni.agent.infrastructure.tool.AgentTool;
import dev.omni.agent.infrastructure.workspace.WorkspaceFiles;
import org.springframework.stereotype.Component;

@Component
public class ReadFileTool implements AgentTool {

    private final WorkspaceFiles workspaceFiles;

    public ReadFileTool(WorkspaceFiles workspaceFiles) {
        this.workspaceFiles = workspaceFiles;
    }

    @Override
    public String name() {
        return "read_file";
    }

    @Override
    public String description() {
        return "读取工作区内的文本文件，可指定起止行，自动拒绝二进制和过大文件。";
    }

    @Override
    public Map<String, Object> parameterSchema() {
        return Map.of(
                "type", "object",
                "required", java.util.List.of("path"),
                "properties", Map.of(
                        "path", Map.of("type", "string", "description", "相对工作区的文件路径"),
                        "startLine", Map.of("type", "integer", "minimum", 1),
                        "endLine", Map.of("type", "integer", "minimum", 1)
                )
        );
    }

    @Override
    public boolean readOnly() {
        return true;
    }

    @Override
    public String execute(Map<String, Object> arguments) throws Exception {
        return workspaceFiles.readFile(
                string(arguments, "path", ""),
                integer(arguments, "startLine", 1),
                integer(arguments, "endLine", 0)
        );
    }

    private String string(Map<String, Object> arguments, String key, String defaultValue) {
        Object value = arguments.get(key);
        return value instanceof String text ? text : defaultValue;
    }

    private int integer(Map<String, Object> arguments, String key, int defaultValue) {
        Object value = arguments.get(key);
        return value instanceof Number number ? number.intValue() : defaultValue;
    }
}
