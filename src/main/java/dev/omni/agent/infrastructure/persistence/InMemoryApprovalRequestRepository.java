package dev.omni.agent.infrastructure.persistence;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import dev.omni.agent.application.model.ApprovalRequest;
import dev.omni.agent.application.port.out.ApprovalRequestRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("memory")
public class InMemoryApprovalRequestRepository implements ApprovalRequestRepository {

    private final ConcurrentMap<String, ApprovalRequest> approvals = new ConcurrentHashMap<>();

    @Override
    public void add(ApprovalRequest approval) {
        approvals.put(approval.id(), approval);
    }

    @Override
    public Optional<ApprovalRequest> findById(String approvalId) {
        return Optional.ofNullable(approvals.get(approvalId));
    }

    @Override
    public void update(ApprovalRequest approval) {
        approvals.put(approval.id(), approval);
    }
}
