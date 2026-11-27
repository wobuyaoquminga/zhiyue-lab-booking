import { createStore } from 'vuex'
import axios from './api.js'
import ai, { aiStoragePlugin } from './components/AiAssistant/aiStore.js'

export default createStore({
  modules: { ai },
  plugins: [aiStoragePlugin],
  state: { user: null, sessionChecked: false },
  getters: {
    isAdmin: (state) => state.user?.role === 'admin',
  },
  mutations: {
    setUser(state, user) {
      state.user = user
      state.sessionChecked = true
    },
  },
  actions: {
    async restoreSession({ commit }) {
      try {
        const response = await axios.get('/auth/me')
        commit('setUser', response.data || null)
      } catch {
        commit('setUser', null)
      }
    },
    async login({ commit }, form) {
      const response = await axios.post('/auth/login', form)
      commit('setUser', response.data)
    },
  },
})
