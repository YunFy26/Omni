package dev.omni.agent.domain.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public final class Conversation {

    public static final String DEFAULT_TITLE = "New conversation";
    private static final int MAX_TITLE_CODE_POINTS = 48;

    private final ConversationId id;
    private final List<Message> messages;
    private final Instant createdAt;
    private String title;
    private boolean archived;
    private Instant updatedAt;
    private long version;

    private Conversation(
            ConversationId id,
            String title,
            boolean archived,
            List<Message> messages,
            Instant createdAt,
            Instant updatedAt,
            long version
    ) {
        if (id == null || createdAt == null || updatedAt == null || version < 0) {
            throw new IllegalArgumentException("对话聚合状态无效");
        }
        this.id = id;
        this.title = normalizeTitleOrDefault(title);
        this.archived = archived;
        this.messages = new ArrayList<>(messages == null ? List.of() : messages);
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.version = version;
    }

    public static Conversation create(ConversationId id, Instant now) {
        return new Conversation(id, DEFAULT_TITLE, false, List.of(), now, now, 0);
    }

    public static Conversation reconstitute(
            ConversationId id,
            String title,
            boolean archived,
            List<Message> messages,
            Instant createdAt,
            Instant updatedAt,
            long version
    ) {
        return new Conversation(id, title, archived, messages, createdAt, updatedAt, version);
    }

    public Conversation copy() {
        return reconstitute(id, title, archived, messages, createdAt, updatedAt, version);
    }

    public void addUserMessage(String text, Instant now) {
        Message message = Message.user(text, now);
        messages.add(message);
        if (DEFAULT_TITLE.equals(title)) {
            title = abbreviate(message.text());
        }
        touch(now);
    }

    public void addAssistantMessage(String text, Instant now) {
        messages.add(Message.assistant(text, now));
        touch(now);
    }

    public void addAssistantToolCalls(List<ToolCall> calls, Instant now) {
        messages.add(Message.assistantToolCalls(calls, now));
        touch(now);
    }

    public void addToolResult(String toolCallId, String output, boolean error, Instant now) {
        messages.add(Message.toolResult(toolCallId, output, error, now));
        touch(now);
    }

    public void rename(String newTitle, Instant now) {
        String normalized = normalizeTitle(newTitle);
        if (normalized.equals(title)) {
            return;
        }
        title = normalized;
        touch(now);
    }

    public void archive(Instant now) {
        if (archived) {
            return;
        }
        archived = true;
        touch(now);
    }

    public void clear(Instant now) {
        if (messages.isEmpty()) {
            return;
        }
        messages.clear();
        title = DEFAULT_TITLE;
        touch(now);
    }

    private void touch(Instant now) {
        if (now == null) {
            throw new IllegalArgumentException("更新时间不能为空");
        }
        updatedAt = now;
        version++;
    }

    private static String abbreviate(String text) {
        String normalized = normalizeWhitespace(text);
        if (normalized.isBlank()) {
            return DEFAULT_TITLE;
        }
        int codePoints = normalized.codePointCount(0, normalized.length());
        if (codePoints <= MAX_TITLE_CODE_POINTS) {
            return normalized;
        }
        int end = normalized.offsetByCodePoints(0, MAX_TITLE_CODE_POINTS);
        return normalized.substring(0, end) + "...";
    }

    private static String normalizeTitleOrDefault(String text) {
        if (text == null || text.isBlank()) {
            return DEFAULT_TITLE;
        }
        return abbreviate(text);
    }

    private static String normalizeTitle(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("会话标题不能为空");
        }
        String normalized = normalizeWhitespace(text);
        if (normalized.isBlank()) {
            throw new IllegalArgumentException("会话标题不能为空");
        }
        if (normalized.codePointCount(0, normalized.length()) > MAX_TITLE_CODE_POINTS) {
            throw new IllegalArgumentException("会话标题不能超过 " + MAX_TITLE_CODE_POINTS + " 个字符");
        }
        return normalized;
    }

    private static String normalizeWhitespace(String text) {
        return text == null ? "" : text.strip().replaceAll("\\s+", " ");
    }

    public ConversationId id() {
        return id;
    }

    public String title() {
        return title;
    }

    public boolean archived() {
        return archived;
    }

    public List<Message> messages() {
        return List.copyOf(messages);
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    public long version() {
        return version;
    }
}
