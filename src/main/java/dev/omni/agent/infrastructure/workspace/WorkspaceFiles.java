package dev.omni.agent.infrastructure.workspace;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.springframework.stereotype.Component;

@Component
public class WorkspaceFiles {

    private static final long MAX_READ_BYTES = 512 * 1024;
    private static final long MAX_SEARCH_BYTES = 1024 * 1024;
    private static final List<String> SKIPPED_DIRS = List.of(
            ".git",
            "target",
            "node_modules",
            "dist",
            ".idea",
            ".vscode"
    );

    private final WorkspacePathResolver paths;

    public WorkspaceFiles(WorkspacePathResolver paths) {
        this.paths = paths;
    }

    public String listFiles(String rawPath, int maxDepth) throws IOException {
        Path start = paths.resolve(rawPath);
        if (!Files.exists(start)) {
            throw new IllegalArgumentException("路径不存在: " + paths.relative(start));
        }
        int depth = maxDepth < 1 ? 2 : Math.min(maxDepth, 8);
        List<Path> entries = new ArrayList<>();
        Files.walkFileTree(start, java.util.Set.of(), depth, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                if (!dir.equals(start) && isSkippedDirectory(dir)) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                if (!dir.equals(start)) {
                    entries.add(dir);
                }
                return entries.size() >= 300 ? FileVisitResult.TERMINATE : FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                entries.add(file);
                return entries.size() >= 300 ? FileVisitResult.TERMINATE : FileVisitResult.CONTINUE;
            }
        });
        List<String> formatted = entries.stream()
                .sorted(Comparator.comparing(paths::relative))
                .map(this::formatEntry)
                .toList();
        return formatted.isEmpty() ? "(empty)" : String.join("\n", formatted);
    }

    public String readFile(String rawPath, int startLine, int endLine) throws IOException {
        Path file = paths.resolve(rawPath);
        requireRegularReadableFile(file);
        if (Files.size(file) > MAX_READ_BYTES) {
            throw new IllegalArgumentException("文件过大，拒绝读取: " + paths.relative(file));
        }
        if (isBinary(file)) {
            throw new IllegalArgumentException("二进制文件不能作为文本读取: " + paths.relative(file));
        }

        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        int start = startLine < 1 ? 1 : startLine;
        int end = endLine < 1 ? lines.size() : Math.min(endLine, lines.size());
        if (start > end && !lines.isEmpty()) {
            throw new IllegalArgumentException("读取行范围无效");
        }

        List<String> selected = new ArrayList<>();
        for (int index = start; index <= end; index++) {
            selected.add(index + " | " + lines.get(index - 1));
        }
        return selected.isEmpty() ? "(empty file)" : String.join("\n", selected);
    }

    public String searchFiles(String rawPath, String query, int maxResults) throws IOException {
        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException("搜索关键词不能为空");
        }
        Path start = paths.resolve(rawPath);
        if (!Files.exists(start)) {
            throw new IllegalArgumentException("路径不存在: " + paths.relative(start));
        }

        String needle = query.toLowerCase(Locale.ROOT);
        int limit = maxResults < 1 ? 50 : Math.min(maxResults, 200);
        List<String> matches = new ArrayList<>();
        List<Path> files = new ArrayList<>();
        Files.walkFileTree(start, java.util.Set.of(), 12, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                if (!dir.equals(start) && isSkippedDirectory(dir)) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (attrs.isRegularFile()) {
                    files.add(file);
                }
                return FileVisitResult.CONTINUE;
            }
        });
        files.sort(Comparator.comparing(paths::relative));
        for (Path file : files) {
            if (matches.size() >= limit) {
                break;
            }
            if (Files.size(file) > MAX_SEARCH_BYTES || isBinary(file)) {
                continue;
            }
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            for (int index = 0; index < lines.size(); index++) {
                if (lines.get(index).toLowerCase(Locale.ROOT).contains(needle)) {
                    matches.add(paths.relative(file) + ":" + (index + 1) + ": " + lines.get(index));
                    if (matches.size() >= limit) {
                        break;
                    }
                }
            }
        }
        return matches.isEmpty() ? "(no matches)" : String.join("\n", matches);
    }

    public String normalizeTarget(String rawPath) {
        return paths.relative(paths.resolve(rawPath));
    }

    private void requireRegularReadableFile(Path file) {
        if (!Files.isRegularFile(file)) {
            throw new IllegalArgumentException("不是可读取文件: " + paths.relative(file));
        }
    }

    private String formatEntry(Path path) {
        String suffix = Files.isDirectory(path) ? "/" : "";
        return paths.relative(path) + suffix;
    }

    private boolean isSkippedDirectory(Path path) {
        Path fileName = path.getFileName();
        return fileName != null && SKIPPED_DIRS.contains(Objects.toString(fileName));
    }

    private boolean isBinary(Path file) throws IOException {
        byte[] bytes = Files.readAllBytes(file);
        int sample = Math.min(bytes.length, 4096);
        for (int index = 0; index < sample; index++) {
            if (bytes[index] == 0) {
                return true;
            }
        }
        return false;
    }
}
