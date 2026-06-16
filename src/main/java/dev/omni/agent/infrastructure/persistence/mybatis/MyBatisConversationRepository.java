package dev.omni.agent.infrastructure.persistence.mybatis;

import java.util.List;
import java.util.Optional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.omni.agent.domain.exception.ConcurrentConversationModificationException;
import dev.omni.agent.domain.exception.ConversationAlreadyExistsException;
import dev.omni.agent.domain.exception.ConversationNotFoundException;
import dev.omni.agent.domain.model.Conversation;
import dev.omni.agent.domain.model.ConversationId;
import dev.omni.agent.domain.model.Message;
import dev.omni.agent.domain.model.MessageId;
import dev.omni.agent.domain.model.MessageRole;
import dev.omni.agent.domain.model.ToolCall;
import dev.omni.agent.domain.repository.ConversationRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Profile("!memory")
public class MyBatisConversationRepository implements ConversationRepository {

    private static final TypeReference<List<ToolCall>> TOOL_CALLS_TYPE =
            new TypeReference<>() {
            };

    private final ConversationMapper conversationMapper;
    private final MessageMapper messageMapper;
    private final ObjectMapper objectMapper;

    public MyBatisConversationRepository(
            ConversationMapper conversationMapper,
            MessageMapper messageMapper,
            ObjectMapper objectMapper
    ) {
        this.conversationMapper = conversationMapper;
        this.messageMapper = messageMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public void add(Conversation conversation) {
        try {
            conversationMapper.insert(toRecord(conversation));
        } catch (RuntimeException exception) {
            if (conversationMapper.selectById(conversation.id().value()) != null) {
                throw new ConversationAlreadyExistsException(conversation.id());
            }
            throw exception;
        }
        insertMessages(conversation);
    }

    @Override
    public List<Conversation> findAll() {
        List<ConversationRecord> records = conversationMapper.selectList(
                new LambdaQueryWrapper<ConversationRecord>()
                        .eq(ConversationRecord::isArchived, false)
        );
        return records.stream()
                .map(record -> toConversation(record, messages(record.getId())))
                .toList();
    }

    @Override
    public Optional<Conversation> findById(ConversationId id) {
        ConversationRecord record = conversationMapper.selectById(id.value());
        if (record == null) {
            return Optional.empty();
        }
        return Optional.of(toConversation(record, messages(id.value())));
    }

    @Override
    @Transactional
    public void update(Conversation conversation, long expectedVersion) {
        LambdaUpdateWrapper<ConversationRecord> update = new LambdaUpdateWrapper<>();
        update.eq(ConversationRecord::getId, conversation.id().value())
                .eq(ConversationRecord::getVersion, expectedVersion)
                .set(ConversationRecord::getTitle, conversation.title())
                .set(ConversationRecord::isArchived, conversation.archived())
                .set(ConversationRecord::getVersion, conversation.version())
                .set(ConversationRecord::getUpdatedAt, conversation.updatedAt());

        int changed = conversationMapper.update(null, update);
        if (changed == 0) {
            ConversationRecord stored = conversationMapper.selectById(conversation.id().value());
            if (stored == null) {
                throw new ConversationNotFoundException(conversation.id());
            }
            throw new ConcurrentConversationModificationException(
                    conversation.id(),
                    expectedVersion,
                    stored.getVersion()
            );
        }

        messageMapper.delete(new LambdaQueryWrapper<MessageRecord>()
                .eq(MessageRecord::getConversationId, conversation.id().value()));
        insertMessages(conversation);
    }

    private void insertMessages(Conversation conversation) {
        List<Message> messages = conversation.messages();
        for (int index = 0; index < messages.size(); index++) {
            messageMapper.insert(toRecord(conversation.id(), messages.get(index), index));
        }
    }

    private List<Message> messages(String conversationId) {
        return messageMapper.selectList(new LambdaQueryWrapper<MessageRecord>()
                        .eq(MessageRecord::getConversationId, conversationId)
                        .orderByAsc(MessageRecord::getSequenceNo))
                .stream()
                .map(this::toMessage)
                .toList();
    }

    private ConversationRecord toRecord(Conversation conversation) {
        ConversationRecord record = new ConversationRecord();
        record.setId(conversation.id().value());
        record.setTitle(conversation.title());
        record.setArchived(conversation.archived());
        record.setVersion(conversation.version());
        record.setCreatedAt(conversation.createdAt());
        record.setUpdatedAt(conversation.updatedAt());
        return record;
    }

    private MessageRecord toRecord(ConversationId conversationId, Message message, int sequenceNo) {
        MessageRecord record = new MessageRecord();
        record.setId(message.id().value());
        record.setConversationId(conversationId.value());
        record.setSequenceNo(sequenceNo);
        record.setRole(message.role().wireName());
        record.setText(message.text());
        record.setToolCallsJson(writeToolCalls(message.toolCalls()));
        record.setToolCallId(message.toolCallId());
        record.setToolError(message.toolError());
        record.setCreatedAt(message.createdAt());
        return record;
    }

    private Conversation toConversation(ConversationRecord record, List<Message> messages) {
        return Conversation.reconstitute(
                new ConversationId(record.getId()),
                record.getTitle(),
                record.isArchived(),
                messages,
                record.getCreatedAt(),
                record.getUpdatedAt(),
                record.getVersion()
        );
    }

    private Message toMessage(MessageRecord record) {
        return new Message(
                new MessageId(record.getId()),
                role(record.getRole()),
                record.getText(),
                readToolCalls(record.getToolCallsJson()),
                record.getToolCallId(),
                record.isToolError(),
                record.getCreatedAt()
        );
    }

    private String writeToolCalls(List<ToolCall> toolCalls) {
        try {
            return objectMapper.writeValueAsString(toolCalls == null ? List.of() : toolCalls);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("工具调用序列化失败", exception);
        }
    }

    private List<ToolCall> readToolCalls(String json) {
        try {
            return objectMapper.readValue(
                    json == null || json.isBlank() ? "[]" : json,
                    TOOL_CALLS_TYPE
            );
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("工具调用反序列化失败", exception);
        }
    }

    private MessageRole role(String wireName) {
        return switch (wireName) {
            case "user" -> MessageRole.USER;
            case "assistant" -> MessageRole.ASSISTANT;
            case "tool" -> MessageRole.TOOL;
            default -> throw new IllegalArgumentException("未知消息角色: " + wireName);
        };
    }
}
