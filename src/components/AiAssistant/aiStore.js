// AI 助手的 Vuex 模块：会话、消息和输入框内容都放在这里，
// 收起面板或切换页面时组件不会丢失状态；刷新页面时从 sessionStorage 恢复。
import { clearSession, fetchStatus, streamChat } from './aiProvider.js'

const STORAGE_KEY = 'lab-ai-assistant'
let controller = null

function newSessionId() {
  return Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 10)
}

function emptyState(userId = null) {
  return {
    userId,
    open: false,
    sessionId: newSessionId(),
    messages: [],
    input: '',
    busy: false,
    status: null,
  }
}

export default {
  namespaced: true,
  state: emptyState(),
  getters: {
    lastAiKey: (state) => [...state.messages].reverse().find((item) => item.role === 'ai')?.key,
  },
  mutations: {
    restore(state, userId) {
      let saved = null
      try {
        saved = JSON.parse(sessionStorage.getItem(STORAGE_KEY))
      } catch {
        saved = null
      }
      const next =
        saved && saved.userId === userId ? { ...emptyState(userId), ...saved } : emptyState(userId)
      // 刷新前没有完成的回复标记为已中断。
      next.messages = next.messages.map((item) =>
        item.status === 'loading' || item.status === 'updating'
          ? { ...item, status: 'abort', tool: '' }
          : item,
      )
      Object.assign(state, next, { busy: false, status: null })
    },
    setOpen(state, open) {
      state.open = open
    },
    setInput(state, input) {
      state.input = input
    },
    setBusy(state, busy) {
      state.busy = busy
    },
    setStatus(state, status) {
      state.status = status
    },
    addMessage(state, item) {
      state.messages.push(item)
    },
    updateMessage(state, { key, patch }) {
      const item = state.messages.find((message) => message.key === key)
      if (item) Object.assign(item, patch)
    },
    appendText(state, { key, text }) {
      const item = state.messages.find((message) => message.key === key)
      if (item) item.content += text
    },
    removeMessage(state, key) {
      state.messages = state.messages.filter((item) => item.key !== key)
    },
    newSession(state) {
      state.sessionId = newSessionId()
      state.messages = []
    },
  },
  actions: {
    async loadStatus({ commit }) {
      try {
        commit('setStatus', await fetchStatus())
      } catch {
        commit('setStatus', null)
      }
    },

    async send({ state, commit }, { text, regenerate = false }) {
      const question = text.trim()
      if (!question || state.busy) return
      if (!regenerate)
        commit('addMessage', { key: 'u' + Date.now(), role: 'user', content: question })
      const key = 'a' + Date.now()
      commit('addMessage', {
        key,
        role: 'ai',
        content: '',
        status: 'loading',
        tool: '',
        error: '',
        question,
      })
      commit('setBusy', true)
      controller = new AbortController()
      try {
        await streamChat({
          sessionId: state.sessionId,
          message: question,
          regenerate,
          signal: controller.signal,
          onEvent(event, data) {
            if (event === 'delta') {
              commit('appendText', { key, text: data.text })
              commit('updateMessage', { key, patch: { status: 'updating', tool: '' } })
            } else if (event === 'tool') {
              commit('updateMessage', { key, patch: { tool: data.text } })
            } else if (event === 'error') {
              commit('updateMessage', {
                key,
                patch: { status: 'error', error: data.message, tool: '' },
              })
            }
          },
        })
        const item = state.messages.find((message) => message.key === key)
        if (item && item.status !== 'error') {
          commit('updateMessage', {
            key,
            patch: { status: item.content ? 'success' : 'error', tool: '' },
          })
          if (!item.content && !item.error)
            commit('updateMessage', { key, patch: { error: 'AI 没有返回内容，请重试' } })
        }
      } catch (error) {
        if (error.name === 'AbortError') {
          commit('updateMessage', { key, patch: { status: 'abort', tool: '' } })
        } else {
          commit('updateMessage', {
            key,
            patch: {
              status: 'error',
              tool: '',
              error: error.message || '网络异常，请检查网络后重试',
            },
          })
        }
      } finally {
        controller = null
        commit('setBusy', false)
      }
    },

    // 重新生成和失败重试都走这里：去掉这条回复，用原问题再问一次，后端同步删除上一轮记忆。
    regenerate({ state, commit, dispatch }, key) {
      const item = state.messages.find((message) => message.key === key)
      if (!item || state.busy) return
      commit('removeMessage', key)
      dispatch('send', { text: item.question, regenerate: true })
    },

    stop() {
      if (controller) controller.abort()
    },

    async newSession({ state, commit, dispatch }) {
      await dispatch('stop')
      const oldSessionId = state.sessionId
      commit('newSession')
      try {
        await clearSession(oldSessionId)
      } catch {
        // 旧会话清理失败不影响开始新会话，Axios 已提示错误。
      }
    },
  },
}

// 把会话写入 sessionStorage，刷新页面后继续显示。
export function aiStoragePlugin(store) {
  store.subscribe((mutation, state) => {
    // 流式片段很密集，等回复状态更新时再一起保存。
    if (
      !mutation.type.startsWith('ai/') ||
      ['ai/setStatus', 'ai/appendText'].includes(mutation.type)
    )
      return
    const { userId, open, sessionId, messages, input } = state.ai
    if (userId === null) return
    sessionStorage.setItem(
      STORAGE_KEY,
      JSON.stringify({ userId, open, sessionId, messages, input }),
    )
  })
}
