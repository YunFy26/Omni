package dev.omni.agent.application.port.out;

import java.util.Optional;

import dev.omni.agent.application.model.ApprovalRequest;

public interface ApprovalRequestRepository {

    void add(ApprovalRequest approval);

    Optional<ApprovalRequest> findById(String approvalId);

    void update(ApprovalRequest approval);
}
