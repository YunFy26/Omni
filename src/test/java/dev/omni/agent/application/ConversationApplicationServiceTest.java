package dev.omni.agent.application;

import static dev.omni.agent.application.AgentEngineTest.properties;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import dev.omni.agent.application.exception.ModelInvocationException;
import dev.omni.agent.application.port.out.LanguageModel;
import dev.omni.agent.application.port.out.ModelResponse;
import dev.omni.agent.application.port.out.ToolCatalog;
import dev.omni.agent.domain.model.MessageRole;
import dev.omni.agent.infrastructure.concurrency.InMemoryConversationLock;
import dev.omni.agent.infrastructure.persistence.InMemoryAgentRunRepository;
import dev.omni.agent.infrastructure.persistence.InMemoryConversationRepository;
import org.junit.jupiter.api.Test;

class ConversationApplicationServiceTest {

    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-06-09T12:00:00Z"),
            ZoneOffset.UTC
    );
    private static final ToolCatalog NO_TOOLS = new ToolCatalog() {
        @Override
        public List<dev.omni.agent.application.port.out.ToolDefinition> definitions() {
            return List.of();
        }

        @Override
        public dev.omni.agent.application.model.ToolExecutionResult execute(
                dev.omni.agent.domain.model.ToolCall call
        ) {
            throw new AssertionError("No tool call expected");
        }
    };

    @Test
    void createsLoadsAndRunsAnExplicitConversation() {
        ConversationApplicationService service = service(
                request -> ModelResponse.text("你好")
        );
        var created = service.createConversation();

        var turn = service.chat(created.id(), "你好");
        var loaded = service.getConversation(created.id());

        assertThat(turn.result().assistantText()).isEqualTo("你好");
        assertThat(loaded.messages()).extracting(message -> message.role())
                .containsExactly(MessageRole.USER, MessageRole.ASSISTANT);
        assertThat(loaded.version()).isEqualTo(2);
    }

    @Test
    void listsConversationSummariesByMostRecentlyUpdatedFirst() {
        ConversationApplicationService service = service(
                request -> ModelResponse.text("ok"),
                new IncrementingClock(Instant.parse("2026-06-09T12:00:00Z"))
        );
        var first = service.createConversation();
        var second = service.createConversation();

        service.chat(first.id(), "first message");
        service.chat(second.id(), "second message");

        assertThat(service.listConversations())
                .extracting(summary -> summary.id())
                .containsExactly(second.id(), first.id());
        assertThat(service.listConversations().get(0))
                .satisfies(summary -> {
                    assertThat(summary.title()).isEqualTo("second message");
                    assertThat(summary.messageCount()).isEqualTo(2);
                    assertThat(summary.version()).isEqualTo(2);
                });
    }

    @Test
    void renamesAndArchivesConversations() {
        ConversationApplicationService service = service(
                request -> ModelResponse.text("ok"),
                new IncrementingClock(Instant.parse("2026-06-09T12:00:00Z"))
        );
        var first = service.createConversation();
        var second = service.createConversation();

        var renamed = service.renameConversation(first.id(), "  Product V1  ");
        service.archiveConversation(first.id());

        assertThat(renamed.title()).isEqualTo("Product V1");
        assertThat(service.getConversation(first.id()).archived()).isTrue();
        assertThat(service.listConversations())
                .extracting(summary -> summary.id())
                .containsExactly(second.id());
    }

    @Test
    void persistsTheUserMessageWhenModelInvocationFails() {
        ConversationApplicationService service = service(request -> {
            throw new ModelInvocationException("provider unavailable");
        });
        var created = service.createConversation();

        assertThatThrownBy(() -> service.chat(created.id(), "不要丢掉这条消息"))
                .isInstanceOf(ModelInvocationException.class);

        var loaded = service.getConversation(created.id());
        assertThat(loaded.messages()).singleElement()
                .satisfies(message -> {
                    assertThat(message.role()).isEqualTo(MessageRole.USER);
                    assertThat(message.text()).isEqualTo("不要丢掉这条消息");
                });
    }

    @Test
    void serializesConcurrentTurnsForTheSameConversation() throws Exception {
        AtomicInteger activeCalls = new AtomicInteger();
        AtomicInteger maxActiveCalls = new AtomicInteger();
        CountDownLatch bothReady = new CountDownLatch(2);

        LanguageModel model = request -> {
            int active = activeCalls.incrementAndGet();
            maxActiveCalls.accumulateAndGet(active, Math::max);
            try {
                Thread.sleep(50);
                return ModelResponse.text("ok");
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new AssertionError(exception);
            } finally {
                activeCalls.decrementAndGet();
            }
        };

        ConversationApplicationService service = service(model);
        var created = service.createConversation();

        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> {
                bothReady.countDown();
                await(bothReady);
                service.chat(created.id(), "first");
            });
            var second = executor.submit(() -> {
                bothReady.countDown();
                await(bothReady);
                service.chat(created.id(), "second");
            });
            first.get(2, TimeUnit.SECONDS);
            second.get(2, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }

        assertThat(maxActiveCalls).hasValue(1);
        assertThat(service.getConversation(created.id()).messages()).hasSize(4);
    }

    private ConversationApplicationService service(LanguageModel languageModel) {
        return service(languageModel, CLOCK);
    }

    private ConversationApplicationService service(LanguageModel languageModel, Clock clock) {
        var repository = new InMemoryConversationRepository();
        var runRepository = new InMemoryAgentRunRepository(clock);
        var lock = new InMemoryConversationLock();
        var engine = new AgentEngine(languageModel, NO_TOOLS, properties(8), clock, runRepository);
        return new ConversationApplicationService(repository, lock, engine, runRepository, clock);
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(2, TimeUnit.SECONDS)) {
                throw new AssertionError("Timed out waiting for concurrent calls");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AssertionError(exception);
        }
    }

    private static final class IncrementingClock extends Clock {

        private final ZoneId zone;
        private Instant current;

        private IncrementingClock(Instant start) {
            this(start, ZoneOffset.UTC);
        }

        private IncrementingClock(Instant start, ZoneId zone) {
            this.current = start;
            this.zone = zone;
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new IncrementingClock(current, zone);
        }

        @Override
        public Instant instant() {
            current = current.plusSeconds(1);
            return current;
        }
    }
}
