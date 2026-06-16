package dev.omni.agent.infrastructure.persistence.mybatis;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.omni.agent.application.model.AgentRun;
import dev.omni.agent.application.model.AgentRunEvent;
import dev.omni.agent.application.model.AgentRunStatus;
import dev.omni.agent.application.port.out.AgentRunRepository;
import dev.omni.agent.domain.model.ConversationId;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Profile("!memory")
public class MyBatisAgentRunRepository implements AgentRunRepository {

    private static final TypeReference<Map<String, Object>> PAYLOAD_TYPE =
            new TypeReference<>() {
            };

    private final AgentRunMapper runMapper;
    private final AgentRunEventMapper eventMapper;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public MyBatisAgentRunRepository(
            AgentRunMapper runMapper,
            AgentRunEventMapper eventMapper,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.runMapper = runMapper;
        this.eventMapper = eventMapper;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Override
    public void add(AgentRun run) {
        runMapper.insert(toRecord(run));
    }

    @Override
    public Optional<AgentRun> findById(String runId) {
        return Optional.ofNullable(runMapper.selectById(runId))
                .map(this::toRun);
    }

    @Override
    public void update(AgentRun run) {
        runMapper.updateById(toRecord(run));
    }

    @Override
    public void appendEvent(String runId, String type, String message) {
        appendEvent(runId, type, message, Map.of());
    }

    @Override
    @Transactional
    public void appendEvent(
            String runId,
            String type,
            String message,
            Map<String, Object> payload
    ) {
        int sequenceNo = events(runId).size();
        eventMapper.insert(toRecord(AgentRunEvent.create(
                runId,
                sequenceNo,
                type,
                message,
                payload,
                Instant.now(clock)
        )));
    }

    @Override
    public List<AgentRunEvent> events(String runId) {
        return eventMapper.selectList(new LambdaQueryWrapper<AgentRunEventRecord>()
                        .eq(AgentRunEventRecord::getRunId, runId)
                        .orderByAsc(AgentRunEventRecord::getSequenceNo))
                .stream()
                .map(this::toEvent)
                .toList();
    }

    private AgentRunRecord toRecord(AgentRun run) {
        AgentRunRecord record = new AgentRunRecord();
        record.setId(run.id());
        record.setConversationId(run.conversationId().value());
        record.setStatus(run.status().name());
        record.setErrorMessage(run.errorMessage());
        record.setCreatedAt(run.createdAt());
        record.setUpdatedAt(run.updatedAt());
        record.setCompletedAt(run.completedAt());
        return record;
    }

    private AgentRun toRun(AgentRunRecord record) {
        return new AgentRun(
                record.getId(),
                new ConversationId(record.getConversationId()),
                AgentRunStatus.valueOf(record.getStatus()),
                record.getErrorMessage(),
                record.getCreatedAt(),
                record.getUpdatedAt(),
                record.getCompletedAt()
        );
    }

    private AgentRunEventRecord toRecord(AgentRunEvent event) {
        AgentRunEventRecord record = new AgentRunEventRecord();
        record.setId(event.id());
        record.setRunId(event.runId());
        record.setSequenceNo(event.sequenceNo());
        record.setType(event.type());
        record.setMessage(event.message());
        record.setPayloadJson(writePayload(event.payload()));
        record.setCreatedAt(event.createdAt());
        return record;
    }

    private AgentRunEvent toEvent(AgentRunEventRecord record) {
        return new AgentRunEvent(
                record.getId(),
                record.getRunId(),
                record.getSequenceNo(),
                record.getType(),
                record.getMessage(),
                readPayload(record.getPayloadJson()),
                record.getCreatedAt()
        );
    }

    private String writePayload(Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(payload == null ? Map.of() : payload);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Run event payload 序列化失败", exception);
        }
    }

    private Map<String, Object> readPayload(String json) {
        try {
            return objectMapper.readValue(json == null || json.isBlank() ? "{}" : json, PAYLOAD_TYPE);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Run event payload 反序列化失败", exception);
        }
    }
}
