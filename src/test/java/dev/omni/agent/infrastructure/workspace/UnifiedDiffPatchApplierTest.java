package dev.omni.agent.infrastructure.workspace;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UnifiedDiffPatchApplierTest {

    @TempDir
    Path root;

    @Test
    void appliesUnifiedDiffToWorkspaceFile() throws Exception {
        Files.writeString(root.resolve("demo.txt"), "one\ntwo\nthree\n");
        UnifiedDiffPatchApplier applier = new UnifiedDiffPatchApplier(
                new WorkspacePathResolver(WorkspacePathResolverTest.properties(root))
        );

        String result = applier.apply(
                "demo.txt",
                """
                --- a/demo.txt
                +++ b/demo.txt
                @@ -1,3 +1,3 @@
                 one
                -two
                +TWO
                 three
                """
        );

        assertThat(result).contains("demo.txt");
        assertThat(Files.readString(root.resolve("demo.txt"))).isEqualTo("one\nTWO\nthree\n");
    }
}
