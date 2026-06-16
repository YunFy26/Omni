async function request(path, options = {}) {
  const response = await fetch(path, {
    headers: {
      'Content-Type': 'application/json',
      ...options.headers,
    },
    ...options,
  })

  if (response.status === 204) return null

  const data = await response.json().catch(() => ({}))
  if (!response.ok) {
    const error = new Error(data.message || data.error || `请求失败（HTTP ${response.status}）`)
    error.status = response.status
    throw error
  }
  return data
}

export const api = {
  config: () => request('/api/config'),
  tools: () => request('/api/tools'),
  conversations: () => request('/api/conversations'),
  createConversation: () =>
    request('/api/conversations', {
      method: 'POST',
    }),
  conversation: (conversationId) =>
    request(`/api/conversations/${conversationId}`),
  renameConversation: (conversationId, title) =>
    request(`/api/conversations/${conversationId}`, {
      method: 'PATCH',
      body: JSON.stringify({ title }),
    }),
  archiveConversation: (conversationId) =>
    request(`/api/conversations/${conversationId}/archive`, {
      method: 'POST',
    }),
  chat: (conversationId, message) =>
    request(`/api/conversations/${conversationId}/turns`, {
      method: 'POST',
      body: JSON.stringify({ message }),
    }),
  reset: (conversationId) =>
    request(`/api/conversations/${conversationId}/messages`, {
      method: 'DELETE',
    }),
  run: (runId) => request(`/api/runs/${runId}`),
  runEvents: (runId) => request(`/api/runs/${runId}/events`),
  approve: (approvalId, message = '') =>
    request(`/api/approvals/${approvalId}/approve`, {
      method: 'POST',
      body: JSON.stringify({ message }),
    }),
  reject: (approvalId, message = '') =>
    request(`/api/approvals/${approvalId}/reject`, {
      method: 'POST',
      body: JSON.stringify({ message }),
    }),
}
