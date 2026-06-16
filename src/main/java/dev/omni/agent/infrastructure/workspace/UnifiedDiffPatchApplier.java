package dev.omni.agent.infrastructure.workspace;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.omni.agent.application.port.out.WorkspacePatchApplier;
import org.springframework.stereotype.Component;

@Component
public class UnifiedDiffPatchApplier implements WorkspacePatchApplier {

    private static final Pattern HUNK_HEADER =
            Pattern.compile("@@ -(\\d+)(?:,(\\d+))? \\+(\\d+)(?:,(\\d+))? @@.*");

    private final WorkspacePathResolver paths;

    public UnifiedDiffPatchApplier(WorkspacePathResolver paths) {
        this.paths = paths;
    }

    @Override
    public String apply(String targetPath, String unifiedDiff) {
        try {
            Path file = paths.resolve(targetPath);
            List<String> original = Files.exists(file)
                    ? Files.readAllLines(file, StandardCharsets.UTF_8)
                    : List.of();
            List<String> patched = applyToLines(original, unifiedDiff);
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            String content = String.join("\n", patched);
            if (!content.isEmpty()) {
                content += "\n";
            }
            Files.writeString(file, content, StandardCharsets.UTF_8);
            return "Patch applied to " + paths.relative(file);
        } catch (IOException exception) {
            throw new IllegalArgumentException("应用补丁失败: " + exception.getMessage(), exception);
        }
    }

    List<String> applyToLines(List<String> original, String unifiedDiff) {
        List<String> diffLines = unifiedDiff == null ? List.of() : unifiedDiff.lines().toList();
        List<String> output = new ArrayList<>();
        int cursor = 0;
        int index = 0;
        boolean sawHunk = false;

        while (index < diffLines.size()) {
            String line = diffLines.get(index);
            Matcher matcher = HUNK_HEADER.matcher(line);
            if (!matcher.matches()) {
                index++;
                continue;
            }

            sawHunk = true;
            int oldStart = Integer.parseInt(matcher.group(1));
            int targetIndex = oldStart == 0 ? 0 : oldStart - 1;
            if (targetIndex < cursor || targetIndex > original.size()) {
                throw new IllegalArgumentException("补丁 hunk 行号与文件不匹配");
            }
            while (cursor < targetIndex) {
                output.add(original.get(cursor++));
            }

            index++;
            while (index < diffLines.size() && !diffLines.get(index).startsWith("@@ ")) {
                String hunkLine = diffLines.get(index);
                if (hunkLine.equals("\\ No newline at end of file")) {
                    index++;
                    continue;
                }
                if (hunkLine.isEmpty()) {
                    throw new IllegalArgumentException("补丁 hunk 行缺少前缀");
                }

                char marker = hunkLine.charAt(0);
                String value = hunkLine.substring(1);
                switch (marker) {
                    case ' ' -> {
                        assertOriginalLine(original, cursor, value);
                        output.add(original.get(cursor++));
                    }
                    case '-' -> {
                        assertOriginalLine(original, cursor, value);
                        cursor++;
                    }
                    case '+' -> output.add(value);
                    default -> throw new IllegalArgumentException("不支持的补丁行: " + hunkLine);
                }
                index++;
            }
        }

        if (!sawHunk) {
            throw new IllegalArgumentException("缺少 unified diff hunk");
        }
        while (cursor < original.size()) {
            output.add(original.get(cursor++));
        }
        return output;
    }

    private void assertOriginalLine(List<String> original, int index, String expected) {
        if (index >= original.size()) {
            throw new IllegalArgumentException("补丁上下文超出文件长度");
        }
        String actual = original.get(index);
        if (!actual.equals(expected)) {
            throw new IllegalArgumentException("补丁上下文不匹配，期望 `" + expected + "`，实际 `" + actual + "`");
        }
    }
}
