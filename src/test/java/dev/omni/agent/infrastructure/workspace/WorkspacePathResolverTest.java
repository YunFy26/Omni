package dev.omni.agent.infrastructure.workspace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;

import dev.omni.config.OmniProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorkspacePathResolverTest {

    @TempDir
    Path root;

    @Test
    void normalizesRelativePathsInsideWorkspace() {
        WorkspacePathResolver resolver = new WorkspacePathResolver(properties(root));

        Path resolved = resolver.resolve("docs/../README.md");

        assertThat(resolved).isEqualTo(root.resolve("README.md").normalize());
        assertThat(resolver.relative(resolved)).isEqualTo("README.md");
    }

    @Test
    void rejectsPathsOutsideWorkspace() {
        WorkspacePathResolver resolver = new WorkspacePathResolver(properties(root));

        assertThatThrownBy(() -> resolver.resolve("../outside.txt"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("工作区根目录");
    }

    static OmniProperties properties(Path root) {
        return new OmniProperties(
                root,
                false,
                8,
                new OmniProperties.Glm(
                        URI.create("https://example.com"),
                        "test",
                        "test-model",
                        Duration.ofSeconds(5)
                )
        );
    }
}
