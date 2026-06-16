<script setup>
import {
  PhCheckCircle,
  PhChatCircle,
  PhCircle,
  PhCircleNotch,
  PhCode,
  PhPlus,
  PhPulse,
  PhWrench,
  PhX,
} from '@phosphor-icons/vue'

defineProps({
  config: Object,
  tools: {
    type: Array,
    default: () => [],
  },
  conversations: {
    type: Array,
    default: () => [],
  },
  activeConversationId: String,
  pending: Boolean,
  connectionState: {
    type: String,
    default: 'connecting',
  },
  open: Boolean,
})

defineEmits(['close', 'create-conversation', 'select-conversation'])

const phases = [
  { number: '01', label: 'Conversation domain', status: 'done' },
  { number: '02', label: 'Tool runtime', status: 'done' },
  { number: '03', label: 'Durable persistence', status: 'next' },
  { number: '04', label: 'Workspace files', status: 'planned' },
  { number: '05', label: 'Shell & permissions', status: 'planned' },
  { number: '06', label: 'Identity & tenancy', status: 'planned' },
]

function formatUpdatedAt(timestamp) {
  if (!timestamp) return 'never'
  return new Intl.DateTimeFormat('zh-CN', {
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(timestamp))
}
</script>

<template>
  <div v-if="open" class="mobile-scrim" @click="$emit('close')"></div>
  <aside class="sidebar" :class="{ 'is-open': open }">
    <header class="brand">
      <div class="brand-mark" aria-hidden="true">
        <span>O</span>
      </div>
      <div>
        <strong>OMNI</strong>
        <small>CODING AGENT</small>
      </div>
      <button class="icon-button mobile-only" aria-label="关闭侧栏" @click="$emit('close')">
        <PhX :size="18" />
      </button>
    </header>

    <section class="sidebar-section runtime-block">
      <div class="section-label">
        <PhPulse :size="14" />
        Runtime
      </div>
      <div class="connection-line">
        <span class="status-dot" :class="connectionState"></span>
        <span>
          {{
            connectionState === 'online'
              ? 'Java backend online'
              : connectionState === 'offline'
                ? 'Backend unavailable'
                : 'Connecting'
          }}
        </span>
      </div>
      <div class="runtime-model">{{ config?.model || 'Waiting for config' }}</div>
      <div class="runtime-detail">
        <span>API key</span>
        <strong :class="{ warning: config && !config.apiKeyConfigured }">
          {{ config?.apiKeyConfigured ? 'configured' : 'missing' }}
        </strong>
      </div>
    </section>

    <section class="sidebar-section conversation-block">
      <div class="section-label">
        <PhChatCircle :size="14" />
        Conversations
        <span class="section-count">{{ conversations.length }}</span>
      </div>
      <button
        class="new-conversation-button"
        :disabled="pending"
        type="button"
        @click="$emit('create-conversation')"
      >
        <PhPlus :size="14" />
        New conversation
      </button>
      <div v-if="conversations.length === 0" class="conversation-empty">
        No conversations yet.
      </div>
      <div v-else class="conversation-list">
        <button
          v-for="item in conversations"
          :key="item.id"
          class="conversation-row"
          :class="{ active: item.id === activeConversationId }"
          :disabled="pending"
          type="button"
          @click="$emit('select-conversation', item.id)"
        >
          <strong>{{ item.title }}</strong>
          <small>
            {{ item.messageCount }} messages · {{ formatUpdatedAt(item.updatedAt) }}
          </small>
        </button>
      </div>
    </section>

    <section class="sidebar-section phase-block">
      <div class="section-label">
        <PhCode :size="14" />
        Product capabilities
      </div>
      <ol class="phase-list">
        <li v-for="phase in phases" :key="phase.number" :class="phase.status">
          <span class="phase-number">{{ phase.number }}</span>
          <span class="phase-icon">
            <PhCheckCircle v-if="phase.status === 'done'" :size="15" weight="fill" />
            <PhCircleNotch v-else-if="phase.status === 'next'" :size="15" />
            <PhCircle v-else :size="12" />
          </span>
          <span>{{ phase.label }}</span>
        </li>
      </ol>
    </section>

    <section class="sidebar-section tool-block">
      <div class="section-label">
        <PhWrench :size="14" />
        Registered tools
        <span class="section-count">{{ tools.length }}</span>
      </div>
      <div class="tool-list">
        <article v-for="tool in tools" :key="tool.name" class="tool-row">
          <div>
            <strong>{{ tool.name }}</strong>
            <small>{{ tool.description }}</small>
          </div>
          <span class="read-badge">{{ tool.readOnly ? 'READ' : 'WRITE' }}</span>
        </article>
      </div>
    </section>

    <footer class="sidebar-footer">
      <span>Spring Boot 3.5</span>
      <span>Java 17</span>
    </footer>
  </aside>
</template>
