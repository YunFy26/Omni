<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from './api'
import OmniSidebar from './components/OmniSidebar.vue'
import ChatWorkspace from './components/ChatWorkspace.vue'
import InspectorPanel from './components/InspectorPanel.vue'

const config = ref(null)
const tools = ref([])
const conversation = ref(null)
const conversations = ref([])
const messages = ref([])
const currentRun = ref(null)
const runEvents = ref([])
const approval = ref(null)
const pending = ref(false)
const booting = ref(true)
const error = ref('')
const sidebarOpen = ref(false)
const inspectorOpen = ref(false)
const conversationStorageKey = 'omni.currentConversationId'

const connectionState = computed(() => {
  if (booting.value) return 'connecting'
  if (error.value && !config.value) return 'offline'
  return 'online'
})

async function loadWorkspace() {
  booting.value = true
  error.value = ''
  try {
    const [nextConfig, nextTools] = await Promise.all([
      api.config(),
      api.tools(),
    ])
    config.value = nextConfig
    tools.value = nextTools
    const nextConversation = await loadConversation()
    setConversation(nextConversation)
    await refreshConversations()
  } catch (err) {
    error.value = err.message
  } finally {
    booting.value = false
  }
}

async function loadConversation() {
  const storedId = localStorage.getItem(conversationStorageKey)
  if (storedId) {
    try {
      return await api.conversation(storedId)
    } catch (err) {
      if (err.status !== 404) throw err
      localStorage.removeItem(conversationStorageKey)
    }
  }

  const created = await api.createConversation()
  localStorage.setItem(conversationStorageKey, created.id)
  return created
}

function setConversation(nextConversation) {
  conversation.value = nextConversation
  messages.value = nextConversation?.messages || []
  if (nextConversation?.id) {
    localStorage.setItem(conversationStorageKey, nextConversation.id)
  }
}

async function applyTurnResponse(response) {
  setConversation(response.conversation)
  approval.value = response.approval || null
  if (response.runId) {
    await refreshRun(response.runId)
  }
}

async function refreshRun(runId) {
  try {
    const [nextRun, nextEvents] = await Promise.all([
      api.run(runId),
      api.runEvents(runId),
    ])
    currentRun.value = nextRun
    runEvents.value = nextEvents
  } catch (err) {
    error.value = err.message
  }
}

async function refreshConversations() {
  conversations.value = await api.conversations()
}

async function refreshConversation() {
  if (!conversation.value?.id) return
  try {
    setConversation(await api.conversation(conversation.value.id))
  } catch {
    // The originating action already carries the useful error.
  }
}

async function sendMessage(text) {
  if (pending.value) return

  pending.value = true
  error.value = ''
  messages.value = [
    ...messages.value,
    {
      role: 'user',
      text,
      toolCalls: [],
      toolCallId: '',
      createdAt: new Date().toISOString(),
      optimistic: true,
    },
  ]

  try {
    const response = await api.chat(conversation.value.id, text)
    await applyTurnResponse(response)
    await refreshConversations()
  } catch (err) {
    error.value = err.message
    await refreshConversation()
    await refreshConversations()
  } finally {
    pending.value = false
  }
}

async function resetConversation() {
  if (pending.value) return
  error.value = ''
  try {
    setConversation(await api.reset(conversation.value.id))
    approval.value = null
    currentRun.value = null
    runEvents.value = []
    await refreshConversations()
  } catch (err) {
    error.value = err.message
  }
}

async function renameConversation() {
  if (pending.value || !conversation.value?.id) return
  const title = window.prompt('New conversation title', conversation.value.title || '')
  if (title === null) return

  error.value = ''
  try {
    setConversation(await api.renameConversation(conversation.value.id, title))
    await refreshConversations()
  } catch (err) {
    error.value = err.message
  }
}

async function archiveConversation() {
  if (pending.value || !conversation.value?.id) return
  error.value = ''
  const archivedId = conversation.value.id

  try {
    await api.archiveConversation(archivedId)
    const remaining = await api.conversations()
    conversations.value = remaining
    const next = remaining.find((item) => item.id !== archivedId) || remaining[0]

    if (next) {
      setConversation(await api.conversation(next.id))
    } else {
      setConversation(await api.createConversation())
      await refreshConversations()
    }
  } catch (err) {
    error.value = err.message
    await refreshConversations()
  }
}

async function createConversation() {
  if (pending.value) return
  error.value = ''
  try {
    const created = await api.createConversation()
    setConversation(created)
    approval.value = null
    currentRun.value = null
    runEvents.value = []
    await refreshConversations()
  } catch (err) {
    error.value = err.message
  }
}

async function selectConversation(conversationId) {
  if (pending.value || conversation.value?.id === conversationId) return
  error.value = ''
  try {
    setConversation(await api.conversation(conversationId))
    approval.value = null
    currentRun.value = null
    runEvents.value = []
    await refreshConversations()
  } catch (err) {
    error.value = err.message
    if (err.status === 404 && localStorage.getItem(conversationStorageKey) === conversationId) {
      localStorage.removeItem(conversationStorageKey)
    }
  }
}

async function approvePatch() {
  if (pending.value || !approval.value?.id) return
  pending.value = true
  error.value = ''
  try {
    const response = await api.approve(approval.value.id, 'Approved from web workspace')
    await applyTurnResponse(response)
    await refreshConversations()
  } catch (err) {
    error.value = err.message
    if (approval.value?.runId) await refreshRun(approval.value.runId)
  } finally {
    pending.value = false
  }
}

async function rejectPatch() {
  if (pending.value || !approval.value?.id) return
  pending.value = true
  error.value = ''
  try {
    const response = await api.reject(approval.value.id, 'Rejected from web workspace')
    await applyTurnResponse(response)
    await refreshConversations()
  } catch (err) {
    error.value = err.message
    if (approval.value?.runId) await refreshRun(approval.value.runId)
  } finally {
    pending.value = false
  }
}

onMounted(loadWorkspace)
</script>

<template>
  <div class="app-shell">
    <OmniSidebar
      :config="config"
      :tools="tools"
      :conversations="conversations"
      :active-conversation-id="conversation?.id"
      :pending="pending"
      :connection-state="connectionState"
      :open="sidebarOpen"
      @create-conversation="createConversation"
      @select-conversation="selectConversation"
      @close="sidebarOpen = false"
    />

    <ChatWorkspace
      :messages="messages"
      :pending="pending"
      :booting="booting"
      :error="error"
      :config="config"
      :conversation="conversation"
      :approval="approval"
      @send="sendMessage"
      @reset="resetConversation"
      @rename="renameConversation"
      @archive="archiveConversation"
      @approve="approvePatch"
      @reject="rejectPatch"
      @open-sidebar="sidebarOpen = true"
      @open-inspector="inspectorOpen = true"
      @dismiss-error="error = ''"
    />

    <InspectorPanel
      :messages="messages"
      :config="config"
      :conversation="conversation"
      :run="currentRun"
      :run-events="runEvents"
      :open="inspectorOpen"
      @close="inspectorOpen = false"
    />
  </div>
</template>
