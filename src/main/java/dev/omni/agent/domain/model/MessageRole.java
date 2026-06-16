package dev.omni.agent.domain.model;

public enum MessageRole {
    USER("user"),
    ASSISTANT("assistant"),
    TOOL("tool");

    private final String wireName;

    MessageRole(String wireName) {
        this.wireName = wireName;
    }

    public String wireName() {
        return wireName;
    }
}
