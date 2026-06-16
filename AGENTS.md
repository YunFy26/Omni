# AGENTS.md

## Project

Omni is a teaching-oriented coding agent rebuilt in Java, but it is developed as
a real product rather than a disposable demo. Keep important agent mechanics
explicit while preserving product-grade domain boundaries, error handling,
concurrency control, and test coverage.

## Commands

```bash
docker compose up -d mysql
mvn spring-boot:run
mvn test
mvn package

cd web && npm install
cd web && npm run dev
cd web && npm run build
```

## Architecture

Omni is a modular monolith. The current bounded context is `agent`:

```text
api/rest
  -> application
  -> domain

infrastructure
  -> application ports
  -> domain repository ports
```

Runtime flow:

```text
HTTP request with conversationId
  -> ConversationApplicationService
  -> per-conversation lock
  -> AgentRun created
  -> ConversationRepository loads Conversation aggregate
  -> AgentEngine
  -> LanguageModel port
  -> GLM adapter
  <- text or tool calls
  -> ToolCatalog port
  -> AgentTool adapter
  -> approval tools may pause with PENDING_APPROVAL
  -> Conversation aggregate records messages
  -> ConversationRepository updates with optimistic version check
```

Important conventions:

- `Conversation` is the aggregate root and owns message-history mutations.
- `ConversationId` is explicit across the API. Do not restore hidden global or
  HTTP-session conversation state.
- `ConversationApplicationService` owns use-case orchestration and
  conversation-level locking.
- `AgentEngine` owns the agent loop and maximum-iteration guard.
- `AgentRun` and `AgentRunEvent` record application-level execution history.
- File modifications must go through `propose_file_patch` approval; do not add
  direct write tools that bypass approval.
- `LanguageModel` isolates application code from provider protocols.
- `ConversationRepository` is a domain port. Persistence implementations belong
  in infrastructure.
- Domain code must not depend on Spring, Jackson, HTTP, GLM, or database models.
- Tool failures become tool results. Model and transport failures cross the HTTP
  boundary as errors.
- Never commit an API key. Use `OMNI_GLM_API_KEY`.

## Adding A Tool

1. Add an `AgentTool` implementation under
   `dev.omni.agent.infrastructure.tool`.
2. Annotate it with `@Component`.
3. Provide a precise JSON Schema as structured Java data.
4. Mark read-only behavior correctly.
5. Add a focused test for branching or side effects.

## Persistence

MySQL 8 plus Flyway is the default development persistence path. Start it with
`docker compose up -d mysql` before running the backend. MyBatis-Plus
entity/mapper classes belong under `infrastructure.persistence.mybatis`; do not
leak persistence entities into `domain`, application models, or API responses.

`InMemoryConversationRepository` is kept for tests and the `memory` profile.
Database `ConversationRepository.update` must preserve the `id + version`
optimistic update contract.

## Frontend

The Vue app is an observability-oriented agent console:

- The center column presents the active conversation.
- The browser stores the explicit current conversation ID.
- Tool call requests and tool results are separate visual states.
- Diff approvals are shown before patches are applied.
- The inspector presents actual backend aggregate history and Run events.
- Keep loading, empty, error, stale-conversation, and mobile states functional.

Do not replace backend conversation state with mocked frontend-only data.

## Documentation

`docs` is the project knowledge base. Do not delete files or folders under
`docs` unless the user explicitly asks for that exact deletion.
