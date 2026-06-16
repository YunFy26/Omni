package dev.omni.agent.infrastructure.tool.workspace;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import dev.omni.agent.application.model.ApprovalStatus;
import dev.omni.agent.application.port.out.ToolExecutionContext;
import dev.omni.agent.domain.model.ConversationId;
import dev.omni.agent.domain.model.ToolCall;
import dev.omni.agent.infrastructure.persistence.InMemoryApprovalRequestRepository;
import dev.omni.agent.infrastructure.workspace.WorkspaceFiles;
import dev.omni.agent.infrastructure.workspace.WorkspacePathResolver;
import dev.omni.config.OmniProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProposeFilePatchToolTest {

    @TempDir
    Path root;

    @Test
    void createsApprovalWithoutWritingFile() throws Exception {
        Files.writeString(root.resolve("demo.txt"), "old\n");
        InMemoryApprovalRequestRepository approvals = new InMemoryApprovalRequestRepository();
        WorkspacePathResolver resolver = new WorkspacePathResolver(
                properties(root)
        );
        ProposeFilePatchTool tool = new ProposeFilePatchTool(
                new WorkspaceFiles(resolver),
                approvals,
                Clock.fixed(Instant.parse("2026-06-09T12:00:00Z"), ZoneOffset.UTC)
        );

        var outcome = tool.execute(
                new ToolCall("call-1", "propose_file_patch", "{}"),
                Map.of(
                        "path", "demo.txt",
                        "unifiedDiff", "@@ -1 +1 @@\n-old\n+new\n",
                        "reason", "test change"
                ),
                new ToolExecutionContext(new ConversationId("conversation-1"), "run-1")
        );

        assertThat(outcome.pendingApproval()).isTrue();
        assertThat(outcome.approval().status()).isEqualTo(ApprovalStatus.PENDING);
        assertThat(approvals.findById(outcome.approval().id())).isPresent();
        assertThat(Files.readString(root.resolve("demo.txt"))).isEqualTo("old\n");
    }

    private OmniProperties properties(Path root) {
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
