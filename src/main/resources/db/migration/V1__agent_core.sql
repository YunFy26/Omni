CREATE TABLE agent_conversations (
    id VARCHAR(64) NOT NULL,
    title VARCHAR(128) NOT NULL,
    archived TINYINT(1) NOT NULL DEFAULT 0,
    version BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_agent_conversations_archived_updated_at (archived, updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE agent_messages (
    id VARCHAR(64) NOT NULL,
    conversation_id VARCHAR(64) NOT NULL,
    sequence_no INT NOT NULL,
    role VARCHAR(24) NOT NULL,
    text LONGTEXT NOT NULL,
    tool_calls_json JSON NOT NULL,
    tool_call_id VARCHAR(128) NOT NULL DEFAULT '',
    tool_error TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_agent_messages_conversation_sequence (conversation_id, sequence_no),
    INDEX idx_agent_messages_conversation_id (conversation_id),
    CONSTRAINT fk_agent_messages_conversation
        FOREIGN KEY (conversation_id) REFERENCES agent_conversations (id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE agent_runs (
    id VARCHAR(64) NOT NULL,
    conversation_id VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL,
    error_message TEXT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    completed_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    INDEX idx_agent_runs_conversation_created_at (conversation_id, created_at),
    CONSTRAINT fk_agent_runs_conversation
        FOREIGN KEY (conversation_id) REFERENCES agent_conversations (id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE agent_run_events (
    id VARCHAR(64) NOT NULL,
    run_id VARCHAR(64) NOT NULL,
    sequence_no INT NOT NULL,
    type VARCHAR(64) NOT NULL,
    message TEXT NOT NULL,
    payload_json JSON NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_agent_run_events_run_sequence (run_id, sequence_no),
    INDEX idx_agent_run_events_run_id (run_id),
    CONSTRAINT fk_agent_run_events_run
        FOREIGN KEY (run_id) REFERENCES agent_runs (id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE agent_approval_requests (
    id VARCHAR(64) NOT NULL,
    conversation_id VARCHAR(64) NOT NULL,
    run_id VARCHAR(64) NOT NULL,
    tool_call_id VARCHAR(128) NOT NULL,
    target_path VARCHAR(1024) NOT NULL,
    unified_diff LONGTEXT NOT NULL,
    reason TEXT NOT NULL,
    status VARCHAR(32) NOT NULL,
    response_message TEXT NULL,
    created_at DATETIME(6) NOT NULL,
    decided_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    INDEX idx_agent_approval_requests_conversation_status (conversation_id, status),
    INDEX idx_agent_approval_requests_run_id (run_id),
    CONSTRAINT fk_agent_approval_requests_conversation
        FOREIGN KEY (conversation_id) REFERENCES agent_conversations (id)
        ON DELETE CASCADE,
    CONSTRAINT fk_agent_approval_requests_run
        FOREIGN KEY (run_id) REFERENCES agent_runs (id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
