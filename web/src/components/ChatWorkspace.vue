<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import {
  PhArrowUp,
  PhBracketsCurly,
  PhArchive,
  PhClock,
  PhDatabase,
  PhPencilSimple,
  PhList,
  PhSidebarSimple,
  PhSparkle,
  PhTrash,
  PhWarningCircle,
  PhWrench,
  PhX,
} from '@phosphor-icons/vue'

const props = defineProps({
  messages: {
    type: Array,
    default: () => [],
  },
  pending: Boolean,
  booting: Boolean,
  error: String,
  config: Object,
  conversation: Object,
  approval: Object,
})

const emit = defineEmits([
  'send',
  'reset',
  'rename',
  'archive',
  'approve',
  'reject',
  'open-sidebar',
  'open-inspector',
  'dismiss-error',
])

const input = ref('')
const textarea = ref(null)
const stream = ref(null)
const hasMessages = computed(() => props.messages.length > 0)

const suggestions = [
  '现在几点了？请使用工具确认。',
  '调用 echo 工具回显：Omni is ready',
  '解释一次 Tool Call 在消息历史中的完整流转。',
]

function send(text = input.value) {
  const value = text.trim()
  if (!value || props.pending) return
  emit('send', value)
  input.value = ''
  nextTick(resize)
}

function onKeydown(event) {
  if (event.key === 'Enter' && !event.shiftKey) {
    event.preventDefault()
    send()
  }
}

function resize() {
  if (!textarea.value) return
  textarea.value.style.height = 'auto'
  textarea.value.style.height = `${Math.min(textarea.value.scrollHeight, 180)}px`
}

function formatTime(timestamp) {
  if (!timestamp) return ''
  return new Intl.DateTimeFormat('zh-CN', {
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  }).format(new Date(timestamp))
}

watch(
  () => props.messages.length,
  async () => {
    await nextTick()
    if (stream.value) stream.value.scrollTop = stream.value.scrollHeight
  },
)
</script>

<template>
  <main class="workspace">
    <header class="workspace-header">
      <div class="header-left">
        <button class="icon-button mobile-only" aria-label="打开导航" @click="$emit('open-sidebar')">
          <PhList :size="20" />
        </button>
        <div>
          <div class="workspace-kicker">
            CONVERSATION / {{ conversation?.id?.slice(0, 8) || 'CREATING' }}
          </div>
          <h1>{{ conversation?.title || 'Agent conversation' }}</h1>
        </div>
      </div>

      <div class="header-actions">
        <div class="model-chip">
          <span class="status-dot online"></span>
          {{ config?.model || 'GLM' }}
        </div>
        <button class="text-button" :disabled="pending || !hasMessages" @click="$emit('reset')">
          <PhTrash :size="15" />
          Reset
        </button>
        <button class="text-button" :disabled="pending || !conversation" @click="$emit('rename')">
          <PhPencilSimple :size="15" />
          Rename
        </button>
        <button class="text-button danger" :disabled="pending || !conversation" @click="$emit('archive')">
          <PhArchive :size="15" />
          Archive
        </button>
        <button
          class="icon-button inspector-trigger"
          aria-label="打开检查器"
          @click="$emit('open-inspector')"
        >
          <PhSidebarSimple :size="19" />
        </button>
      </div>
    </header>

    <div v-if="error" class="error-banner">
      <PhWarningCircle :size="18" weight="fill" />
      <span>{{ error }}</span>
      <button aria-label="关闭错误提示" @click="$emit('dismiss-error')">
        <PhX :size="16" />
      </button>
    </div>

    <section v-if="approval" class="approval-panel" aria-label="文件修改审批">
      <div class="approval-copy">
        <span class="approval-label">PENDING APPROVAL</span>
        <h2>{{ approval.targetPath }}</h2>
        <p>{{ approval.reason || '模型请求应用这段文件补丁。' }}</p>
      </div>
      <pre>{{ approval.unifiedDiff }}</pre>
      <div class="approval-actions">
        <button class="text-button" :disabled="pending" @click="$emit('reject')">Reject</button>
        <button class="text-button approve" :disabled="pending" @click="$emit('approve')">Approve & Continue</button>
      </div>
    </section>

    <section ref="stream" class="message-stream">
      <div v-if="booting" class="loading-layout" aria-label="正在连接后端">
        <div class="skeleton skeleton-short"></div>
        <div class="skeleton"></div>
        <div class="skeleton skeleton-medium"></div>
      </div>

      <div v-else-if="!hasMessages" class="empty-state">
        <div class="empty-orbit" aria-hidden="true">
          <div class="orbit-core">O</div>
          <span class="orbit-node node-one"></span>
          <span class="orbit-node node-two"></span>
          <span class="orbit-node node-three"></span>
        </div>
        <div class="empty-copy">
          <span class="empty-label">OMNI / AGENT WORKSPACE</span>
          <h2>Observe the loop,<br />not just the answer.</h2>
          <p>每一次模型推理、工具请求与结果回填，都会留在右侧状态检查器中。</p>
        </div>
        <div class="suggestion-list">
          <button v-for="suggestion in suggestions" :key="suggestion" @click="send(suggestion)">
            <span>{{ suggestion }}</span>
            <PhArrowUp :size="15" />
          </button>
        </div>
      </div>

      <template v-else>
        <article
          v-for="(message, index) in messages"
          :key="`${message.createdAt}-${index}`"
          class="message"
          :class="[`message-${message.role}`, { optimistic: message.optimistic }]"
        >
          <div class="message-rail">
            <div class="message-avatar">
              <span v-if="message.role === 'user'">YU</span>
              <PhWrench v-else-if="message.role === 'tool'" :size="15" />
              <span v-else>O</span>
            </div>
            <div v-if="index < messages.length - 1" class="rail-line"></div>
          </div>

          <div class="message-body">
            <div class="message-meta">
              <strong>
                {{
                  message.role === 'user'
                    ? 'You'
                    : message.role === 'tool'
                      ? 'Tool result'
                      : 'Omni'
                }}
              </strong>
              <span>{{ formatTime(message.createdAt) }}</span>
              <span v-if="message.optimistic" class="pending-label">sending</span>
            </div>

            <p v-if="message.text" class="message-text">{{ message.text }}</p>

            <div v-if="message.toolCalls?.length" class="tool-call-group">
              <div class="tool-call-title">
                <PhBracketsCurly :size="16" />
                Model requested {{ message.toolCalls.length }} tool call{{
                  message.toolCalls.length > 1 ? 's' : ''
                }}
              </div>
              <article v-for="call in message.toolCalls" :key="call.id" class="tool-call">
                <div>
                  <span class="tool-call-name">{{ call.name }}</span>
                  <span class="tool-call-id">{{ call.id }}</span>
                </div>
                <code>{{ call.arguments }}</code>
              </article>
            </div>

            <div v-if="message.role === 'tool'" class="tool-result-meta">
              <PhDatabase :size="14" />
              <span>CALL ID</span>
              <code>{{ message.toolCallId }}</code>
            </div>
          </div>
        </article>

        <article v-if="pending" class="message message-assistant thinking-message">
          <div class="message-rail">
            <div class="message-avatar"><span>O</span></div>
          </div>
          <div class="message-body">
            <div class="message-meta">
              <strong>Omni</strong>
              <span>running agent loop</span>
            </div>
            <div class="thinking-line">
              <span></span><span></span><span></span>
            </div>
          </div>
        </article>
      </template>
    </section>

    <footer class="composer-wrap">
      <div class="composer">
        <textarea
          ref="textarea"
          v-model="input"
          rows="1"
          placeholder="Ask Omni to reason or use a tool..."
          :disabled="pending || booting"
          aria-label="发送给 Omni 的消息"
          @input="resize"
          @keydown="onKeydown"
        ></textarea>
        <button
          class="send-button"
          :disabled="pending || !input.trim()"
          aria-label="发送消息"
          @click="send()"
        >
          <PhArrowUp :size="18" weight="bold" />
        </button>
      </div>
      <div class="composer-meta">
        <span><PhClock :size="13" /> Enter to send</span>
        <span><PhSparkle :size="13" /> Tool loop capped at {{ config?.maxIterations || 8 }}</span>
      </div>
    </footer>
  </main>
</template>
