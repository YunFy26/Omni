package dev.omni.agent.infrastructure.persistence.mybatis;

import java.util.Optional;

import dev.omni.agent.application.model.ApprovalRequest;
import dev.omni.agent.application.model.ApprovalStatus;
import dev.omni.agent.application.port.out.ApprovalRequestRepository;
import dev.omni.agent.domain.model.ConversationId;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("!memory")
public class MyBatisApprovalRequestRepository implements ApprovalRequestRepository {

    private final ApprovalRequestMapper mapper;

    public MyBatisApprovalRequestRepository(ApprovalRequestMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void add(ApprovalRequest approval) {
        mapper.insert(toRecord(approval));
    }

    @Override
    public Optional<ApprovalRequest> findById(String approvalId) {
        return Optional.ofNullable(mapper.selectById(approvalId))
                .map(this::toApproval);
    }

    @Override
    public void update(ApprovalRequest approval) {
        mapper.updateById(toRecord(approval));
    }

    private ApprovalRequestRecord toRecord(ApprovalRequest approval) {
        ApprovalRequestRecord record = new ApprovalRequestRecord();
        record.setId(approval.id());
        record.setConversationId(approval.conversationId().value());
        record.setRunId(approval.runId());
        record.setToolCallId(approval.toolCallId());
        record.setTargetPath(approval.targetPath());
        record.setUnifiedDiff(approval.unifiedDiff());
        record.setReason(approval.reason());
        record.setStatus(approval.status().name());
        record.setResponseMessage(approval.responseMessage());
        record.setCreatedAt(approval.createdAt());
        record.setDecidedAt(approval.decidedAt());
        return record;
    }

    private ApprovalRequest toApproval(ApprovalRequestRecord record) {
        return new ApprovalRequest(
                record.getId(),
                new ConversationId(record.getConversationId()),
                record.getRunId(),
                record.getToolCallId(),
                record.getTargetPath(),
                record.getUnifiedDiff(),
                record.getReason(),
                ApprovalStatus.valueOf(record.getStatus()),
                record.getResponseMessage(),
                record.getCreatedAt(),
                record.getDecidedAt()
        );
    }
}
