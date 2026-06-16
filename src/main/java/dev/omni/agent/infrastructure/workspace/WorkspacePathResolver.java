package dev.omni.agent.infrastructure.workspace;

import java.nio.file.Path;

import dev.omni.config.OmniProperties;
import org.springframework.stereotype.Component;

@Component
public class WorkspacePathResolver {

    private final Path root;

    public WorkspacePathResolver(OmniProperties properties) {
        this.root = properties.rootDir().toAbsolutePath().normalize();
    }

    public Path root() {
        return root;
    }

    public Path resolve(String rawPath) {
        Path requested = rawPath == null || rawPath.isBlank()
                ? Path.of("")
                : Path.of(rawPath.strip());
        Path resolved = requested.isAbsolute()
                ? requested.normalize()
                : root.resolve(requested).normalize();
        if (!resolved.startsWith(root)) {
            throw new IllegalArgumentException("路径不能越过工作区根目录");
        }
        return resolved;
    }

    public String relative(Path path) {
        Path normalized = path.toAbsolutePath().normalize();
        if (!normalized.startsWith(root)) {
            throw new IllegalArgumentException("路径不能越过工作区根目录");
        }
        Path relative = root.relativize(normalized);
        String value = relative.toString().replace('\\', '/');
        return value.isBlank() ? "." : value;
    }
}
