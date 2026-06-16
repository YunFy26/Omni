package dev.omni.agent.infrastructure.tool.workspace;

import java.util.Map;

import dev.omni.agent.infrastructure.tool.AgentTool;
import dev.omni.agent.infrastructure.workspace.WorkspaceFiles;
import org.springframework.stereotype.Component;

@Component
public class SearchFilesTool implements AgentTool {

    private final WorkspaceFiles workspaceFiles;

    public SearchFilesTool(WorkspaceFiles workspaceFiles) {
        this.workspaceFiles = workspaceFiles;
    }

    @Override
    public String name() {
        return "search_files";
    }

    @Override
    public String description() {
        return "在工作区文本文件中按关键词搜索，自动跳过二进制文件和过大文件。";
    }

    @Override
    public Map<String, Object> parameterSchema() {
        return Map.of(
                "type", "object",
                "required", java.util.List.of("query"),
                "properties", Map.of(
                        "path", Map.of("type", "string", "description", "相对工作区的搜索目录，默认 ."),
                        "query", Map.of("type", "string", "description", "搜索关键词"),
                        "maxResults", Map.of("type", "integer", "minimum", 1, "maximum", 200)
                )
        );
    }

    @Override
    public boolean readOnly() {
        return true;
    }

    @Override
    public String execute(Map<String, Object> arguments) throws Exception {
        return workspaceFiles.searchFiles(
                string(arguments, "path", "."),
                string(arguments, "query", ""),
                integer(arguments, "maxResults", 50)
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
