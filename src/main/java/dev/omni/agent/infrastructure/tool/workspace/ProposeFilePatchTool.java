package dev.omni.agent.infrastructure.tool.workspace;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;

import dev.omni.agent.application.model.ApprovalRequest;
import dev.omni.agent.application.model.ApprovalRequestView;
import dev.omni.agent.application.model.ToolExecutionOutcome;
import dev.omni.agent.application.model.ToolExecutionResult;
import dev.omni.agent.application.port.out.ApprovalRequestRepository;
import dev.omni.agent.application.port.out.ToolExecutionContext;
import dev.omni.agent.domain.model.ToolCall;
import dev.omni.agent.infrastructure.tool.AgentTool;
import dev.omni.agent.infrastructure.workspace.WorkspaceFiles;
import org.springframework.stereotype.Component;

@Component
public class ProposeFilePatchTool implements AgentTool {

    private final WorkspaceFiles workspaceFiles;
    private final ApprovalRequestRepository approvalRepository;
    private final Clock clock;

    public ProposeFilePatchTool(
            WorkspaceFiles workspaceFiles,
            ApprovalRequestRepository approvalRepository,
            Clock clock
    ) {
        this.workspaceFiles = workspaceFiles;
        this.approvalRepository = approvalRepository;
        this.clock = clock;
    }

    @Override
    public String name() {
        return "propose_file_patch";
    }

    @Override
    public String description() {
        return "提出一个 unified diff 文件修改请求。该工具只创建审批，不会直接写文件。";
    }

    @Override
    public Map<String, Object> parameterSchema() {
        return Map.of(
                "type", "object",
                "required", java.util.List.of("path", "unifiedDiff", "reason"),
                "properties", Map.of(
                        "path", Map.of("type", "string", "description", "相对工作区的目标文件路径"),
                        "unifiedDiff", Map.of("type", "string", "description", "针对目标文件的 unified diff"),
                        "reason", Map.of("type", "string", "description", "为什么需要这个修改")
                )
        );
    }

    @Override
    public boolean readOnly() {
        return false;
    }

    @Override
    public String execute(Map<String, Object> arguments) {
        throw new UnsupportedOperationException("propose_file_patch 必须在 Agent run 上下文中执行");
    }

    @Override
    public ToolExecutionOutcome execute(
            ToolCall call,
            Map<String, Object> arguments,
            ToolExecutionContext context
    ) {
        if (context == null || !context.hasRun()) {
            throw new IllegalArgumentException("propose_file_patch 缺少 run 上下文");
        }
        String targetPath = workspaceFiles.normalizeTarget(requiredString(arguments, "path"));
        String unifiedDiff = requiredString(arguments, "unifiedDiff");
        String reason = requiredString(arguments, "reason");
        ApprovalRequest approval = ApprovalRequest.pending(
                context.conversationId(),
                context.runId(),
                call.id(),
                targetPath,
                unifiedDiff,
                reason,
                Instant.now(clock)
        );
        approvalRepository.add(approval);
        ToolExecutionResult result = new ToolExecutionResult(
                call.id(),
                call.name(),
                "等待用户审批: " + approval.id(),
                false
        );
        return ToolExecutionOutcome.pendingApproval(result, ApprovalRequestView.from(approval));
    }

    private String requiredString(Map<String, Object> arguments, String key) {
        Object value = arguments.get(key);
        if (!(value instanceof String text) || text.isBlank()) {
            throw new IllegalArgumentException(key + " 不能为空");
        }
        return text;
    }
}
