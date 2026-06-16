package dev.omni.agent.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

class ConversationTest {

    private static final Instant NOW = Instant.parse("2026-06-09T12:00:00Z");

    @Test
    void ownsMessageHistoryTitleAndVersion() {
        Conversation conversation = Conversation.create(
                new ConversationId("conversation-1"),
                NOW
        );

        conversation.addUserMessage("  帮我分析这个项目的领域边界  ", NOW.plusSeconds(1));
        conversation.addAssistantToolCalls(
                List.of(new ToolCall("call-1", "echo", "{}")),
                NOW.plusSeconds(2)
        );
        conversation.addToolResult(
                "call-1",
                "done",
                false,
                NOW.plusSeconds(3)
        );
        conversation.addAssistantMessage("分析完成", NOW.plusSeconds(4));

        assertThat(conversation.title()).isEqualTo("帮我分析这个项目的领域边界");
        assertThat(conversation.version()).isEqualTo(4);
        assertThat(conversation.messages()).extracting(Message::role)
                .containsExactly(
                        MessageRole.USER,
                        MessageRole.ASSISTANT,
                        MessageRole.TOOL,
                        MessageRole.ASSISTANT
                );
    }

    @Test
    void protectsAggregateHistoryFromExternalMutation() {
        Conversation conversation = Conversation.create(
                new ConversationId("conversation-1"),
                NOW
        );
        conversation.addUserMessage("hello", NOW);

        assertThatThrownBy(() -> conversation.messages().clear())
                .isInstanceOf(UnsupportedOperationException.class);
        assertThat(conversation.messages()).hasSize(1);
    }

    @Test
    void resetRestoresEmptyConversationState() {
        Conversation conversation = Conversation.create(
                new ConversationId("conversation-1"),
                NOW
        );
        conversation.addUserMessage("hello", NOW.plusSeconds(1));

        conversation.clear(NOW.plusSeconds(2));

        assertThat(conversation.messages()).isEmpty();
        assertThat(conversation.title()).isEqualTo(Conversation.DEFAULT_TITLE);
        assertThat(conversation.version()).isEqualTo(2);
    }

    @Test
    void renamesConversationWithDomainValidation() {
        Conversation conversation = Conversation.create(
                new ConversationId("conversation-1"),
                NOW
        );

        conversation.rename("  Product   plan  ", NOW.plusSeconds(1));

        assertThat(conversation.title()).isEqualTo("Product plan");
        assertThat(conversation.version()).isEqualTo(1);
        assertThatThrownBy(() -> conversation.rename("   ", NOW.plusSeconds(2)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("标题不能为空");
    }

    @Test
    void archivesConversationAsAggregateState() {
        Conversation conversation = Conversation.create(
                new ConversationId("conversation-1"),
                NOW
        );

        conversation.archive(NOW.plusSeconds(1));
        conversation.archive(NOW.plusSeconds(2));

        assertThat(conversation.archived()).isTrue();
        assertThat(conversation.version()).isEqualTo(1);
    }
}
