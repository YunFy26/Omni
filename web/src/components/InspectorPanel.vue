<script setup>
import { computed, ref } from 'vue'
import {
  PhBracketsCurly,
  PhDatabase,
  PhGear,
  PhShieldCheck,
  PhX,
} from '@phosphor-icons/vue'

const props = defineProps({
  messages: {
    type: Array,
    default: () => [],
  },
  config: Object,
  conversation: Object,
  run: Object,
  runEvents: {
    type: Array,
    default: () => [],
  },
  open: Boolean,
})

defineEmits(['close'])

const activeTab = ref('state')
const toolCallCount = computed(() =>
  props.messages.reduce((count, message) => count + (message.toolCalls?.length || 0), 0),
)

function compactText(message) {
  if (message.text) return message.text
  if (message.toolCalls?.length) {
    return message.toolCalls.map((call) => `${call.name}(${call.arguments})`).join(', ')
  }
  return '(empty message)'
}
</script>

<template>
  <div v-if="open" class="mobile-scrim inspector-scrim" @click="$emit('close')"></div>
  <aside class="inspector" :class="{ 'is-open': open }">
    <header class="inspector-header">
      <div>
        <span>LIVE INSPECTOR</span>
        <h2>Agent internals</h2>
      </div>
      <button class="icon-button inspector-close" aria-label="关闭检查器" @click="$emit('close')">
        <PhX :size="18" />
      </button>
    </header>

    <nav class="inspector-tabs" aria-label="检查器标签">
      <button :class="{ active: activeTab === 'state' }" @click="activeTab = 'state'">
        <PhDatabase :size="15" />
        State
      </button>
      <button :class="{ active: activeTab === 'runtime' }" @click="activeTab = 'runtime'">
        <PhGear :size="15" />
        Runtime
      </button>
      <button :class="{ active: activeTab === 'run' }" @click="activeTab = 'run'">
        <PhBracketsCurly :size="15" />
        Run
      </button>
    </nav>

    <div v-if="activeTab === 'state'" class="inspector-body">
      <div class="metric-grid">
        <div>
          <span>MESSAGES</span>
          <strong>{{ messages.length }}</strong>
        </div>
        <div>
          <span>TOOL CALLS</span>
          <strong>{{ toolCallCount }}</strong>
        </div>
      </div>

      <dl class="config-list conversation-meta">
        <div>
          <dt>Conversation</dt>
          <dd>{{ conversation?.id || '—' }}</dd>
        </div>
        <div>
          <dt>Version</dt>
          <dd>{{ conversation?.version ?? '—' }}</dd>
        </div>
      </dl>

      <div class="inspector-section-title">
        <span>MESSAGE HISTORY</span>
        <small>full context</small>
      </div>

      <div v-if="messages.length === 0" class="inspector-empty">
        消息历史为空。发送第一条消息后，这里会显示模型每轮收到的上下文。
      </div>

      <ol v-else class="state-timeline">
        <li v-for="(message, index) in messages" :key="`${message.createdAt}-${index}`">
          <span class="timeline-index">{{ String(index + 1).padStart(2, '0') }}</span>
          <div>
            <div class="timeline-role">
              <span :class="message.role">{{ message.role }}</span>
              <PhBracketsCurly v-if="message.toolCalls?.length" :size="13" />
            </div>
            <p>{{ compactText(message) }}</p>
            <code v-if="message.toolCallId">{{ message.toolCallId }}</code>
          </div>
        </li>
      </ol>
    </div>

    <div v-else-if="activeTab === 'runtime'" class="inspector-body">
      <div class="runtime-card">
        <div class="runtime-card-icon"><PhShieldCheck :size="20" /></div>
        <div>
          <span>API STATUS</span>
          <strong>{{ config?.apiKeyConfigured ? 'Ready' : 'Configuration required' }}</strong>
          <p>
            {{
              config?.apiKeyConfigured
                ? 'The API key is loaded from the environment.'
                : 'Set OMNI_GLM_API_KEY before sending a message.'
            }}
          </p>
        </div>
      </div>

      <dl class="config-list">
        <div>
          <dt>Model</dt>
          <dd>{{ config?.model || '—' }}</dd>
        </div>
        <div>
          <dt>Base URL</dt>
          <dd>{{ config?.baseUrl || '—' }}</dd>
        </div>
        <div>
          <dt>Workspace</dt>
          <dd>{{ config?.rootDir || '—' }}</dd>
        </div>
        <div>
          <dt>Loop limit</dt>
          <dd>{{ config?.maxIterations || '—' }}</dd>
        </div>
        <div>
          <dt>Writes</dt>
          <dd>{{ config?.allowWrites ? 'allowed' : 'disabled' }}</dd>
        </div>
      </dl>
    </div>

    <div v-else class="inspector-body">
      <dl class="config-list conversation-meta">
        <div>
          <dt>Run</dt>
          <dd>{{ run?.id || '—' }}</dd>
        </div>
        <div>
          <dt>Status</dt>
          <dd>{{ run?.status || '—' }}</dd>
        </div>
      </dl>

      <div class="inspector-section-title">
        <span>RUN EVENTS</span>
        <small>{{ runEvents.length }} events</small>
      </div>

      <div v-if="runEvents.length === 0" class="inspector-empty">
        当前还没有 run 事件。发送一次消息后，这里会显示模型请求、工具调用和审批状态。
      </div>

      <ol v-else class="state-timeline">
        <li v-for="event in runEvents" :key="event.id">
          <span class="timeline-index">{{ String(event.sequenceNo + 1).padStart(2, '0') }}</span>
          <div>
            <div class="timeline-role">
              <span>{{ event.type }}</span>
            </div>
            <p>{{ event.message }}</p>
            <code v-if="Object.keys(event.payload || {}).length">{{ JSON.stringify(event.payload) }}</code>
          </div>
        </li>
      </ol>
    </div>

    <footer class="inspector-footer">
      {{ config?.persistence === 'in-memory' ? 'In-memory repository' : config?.persistence }}
      · explicit conversation identity
    </footer>
  </aside>
</template>
