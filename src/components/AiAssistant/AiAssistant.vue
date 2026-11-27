<script setup>
import { computed, h, nextTick, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useStore } from 'vuex'
import { message } from 'ant-design-vue'
import { Actions, BubbleList, Prompts, Sender, Welcome } from 'ant-design-x-vue'
import { HighlightCode, XMarkdown } from '@ant-design-x-vue/x-markdown'
import '@ant-design-x-vue/x-markdown/themes/light.css'
import {
  CopyOutlined,
  DownOutlined,
  ExclamationCircleOutlined,
  FormOutlined,
  LoadingOutlined,
  RedoOutlined,
  RobotOutlined,
  UpOutlined,
} from '@ant-design/icons-vue'
import './aiAssistant.css'

const store = useStore()
const router = useRouter()
const listRef = ref()
const user = computed(() => store.state.user)
const admin = computed(() => store.getters.isAdmin)
const ai = computed(() => store.state.ai)
const input = computed({
  get: () => ai.value.input,
  set: (value) => store.commit('ai/setInput', value),
})

const prompts = computed(() =>
  admin.value
    ? [
        { key: '今天有哪些实验室还有空闲时段？', label: '今天有哪些实验室还有空闲时段？' },
        { key: '哪些实验室正在维护或暂停预约？', label: '哪些实验室正在维护或暂停预约？' },
        { key: '计算机实验室 A-305 有哪些设备？', label: '计算机实验室 A-305 有哪些设备？' },
      ]
    : [
        { key: '今天有哪些实验室还有空闲时段？', label: '今天有哪些实验室还有空闲时段？' },
        { key: '明天下午计算机实验室还能预约吗？', label: '明天下午计算机实验室还能预约吗？' },
        { key: '帮我预约一个实验室', label: '帮我预约一个实验室' },
        { key: '查看我的预约', label: '查看我的预约' },
      ],
)

onMounted(() => {
  store.commit('ai/restore', user.value.id)
  store.dispatch('ai/loadStatus')
})

// 换账号登录时清空上一位用户的会话。
watch(
  () => user.value?.id,
  (id) => {
    if (id && id !== ai.value.userId) store.commit('ai/restore', id)
  },
)

function open() {
  store.commit('ai/setOpen', true)
  store.dispatch('ai/loadStatus')
  nextTick(() => listRef.value?.scrollTo({ top: 'bottom', behavior: 'instant' }))
}

function send(text) {
  if (!text.trim() || ai.value.busy) return
  store.commit('ai/setInput', '')
  store.dispatch('ai/send', { text })
}

async function copy(text) {
  try {
    await navigator.clipboard.writeText(text)
  } catch {
    // 非 HTTPS 页面没有剪贴板 API，退回到选中文本复制。
    const area = document.createElement('textarea')
    area.value = text
    document.body.appendChild(area)
    area.select()
    document.execCommand('copy')
    area.remove()
  }
  message.success('已复制')
}

function renderMarkdown(item) {
  return h(XMarkdown, {
    class: 'ai-markdown',
    content: item.content,
    streaming: { hasNextChunk: item.status === 'updating', incompleteMarkdown: 'complete', tail: true },
    components: { code: HighlightCode },
    escapeRawHtml: true,
    openLinksInNewTab: true,
  })
}

function renderAi(item) {
  const parts = []
  if (item.content) parts.push(renderMarkdown(item))
  if (item.status === 'abort') parts.push(h('div', { class: 'ai-note' }, '已停止生成'))
  if (item.status === 'error') {
    parts.push(
      h('div', { class: 'ai-error' }, [
        h(ExclamationCircleOutlined),
        h('span', item.error),
        h(
          'a',
          { class: 'ai-retry', onClick: () => store.dispatch('ai/regenerate', item.key) },
          '重试',
        ),
      ]),
    )
  }
  return h('div', parts)
}

function renderActions(item) {
  if (!['success', 'abort'].includes(item.status) || !item.content) return null
  const items = [
    { key: 'copy', label: '复制', icon: h(CopyOutlined), onItemClick: () => copy(item.content) },
  ]
  if (item.key === store.getters['ai/lastAiKey'] && !ai.value.busy) {
    items.push({
      key: 'regenerate',
      label: '重新生成',
      icon: h(RedoOutlined),
      onItemClick: () => store.dispatch('ai/regenerate', item.key),
    })
  }
  return h(Actions, { items, variant: 'borderless' })
}

const bubbles = computed(() =>
  ai.value.messages.map((item) =>
    item.role === 'user'
      ? { key: item.key, role: 'user', content: item.content }
      : {
          key: item.key,
          role: 'ai',
          content: item.content,
          loading: item.status === 'loading',
          header: item.tool
            ? h('span', { class: 'ai-tool' }, [h(LoadingOutlined), ' ', item.tool])
            : undefined,
          contentRender: () => renderAi(item),
          footer: renderActions(item),
        },
  ),
)

const roles = {
  ai: {
    placement: 'start',
    variant: 'borderless',
    avatar: () => h('span', { class: 'ai-avatar' }, [h(RobotOutlined)]),
    classNames: { content: 'ai-bubble-ai' },
  },
  user: { placement: 'end', shape: 'corner', classNames: { content: 'ai-bubble-user' } },
}
</script>

<template>
  <div class="ai-assistant">
    <Transition name="ai-bar">
      <button
        v-show="!ai.open"
        type="button"
        class="ai-bar"
        aria-label="展开 AI 智能助手"
        @click="open"
      >
        <span class="ai-bar-icon"><RobotOutlined /></span>
        <span class="ai-bar-title">AI 智能助手</span>
        <span v-if="ai.busy" class="ai-bar-busy"><LoadingOutlined /></span>
        <UpOutlined class="ai-bar-arrow" />
      </button>
    </Transition>

    <Transition name="ai-panel">
      <section v-show="ai.open" class="ai-panel" aria-label="AI 智能助手">
        <header class="ai-header">
          <span class="ai-avatar"><RobotOutlined /></span>
          <div class="ai-header-title">
            <strong>AI 智能助手</strong>
            <span>{{ ai.status?.model ? 'DeepSeek · ' + ai.status.model : '实验室查询与预约' }}</span>
          </div>
          <a-button
            type="text"
            title="新建会话"
            aria-label="新建会话"
            @click="store.dispatch('ai/newSession')"
            ><FormOutlined
          /></a-button>
          <a-button
            type="text"
            title="收起"
            aria-label="收起"
            @click="store.commit('ai/setOpen', false)"
            ><DownOutlined
          /></a-button>
        </header>

        <div class="ai-body">
          <a-alert
            v-if="ai.status && (!ai.status.enabled || !ai.status.configured)"
            type="warning"
            show-icon
            class="ai-alert"
            :message="!ai.status.enabled ? 'AI 助手已被管理员关闭' : '尚未配置 DeepSeek API Key'"
          >
            <template v-if="admin" #action>
              <a-button size="small" type="link" @click="router.push('/admin/ai')">去设置</a-button>
            </template>
          </a-alert>
          <div v-if="ai.messages.length === 0" class="ai-welcome">
            <Welcome
              variant="borderless"
              :icon="h('span', { class: 'ai-avatar ai-avatar-large' }, [h(RobotOutlined)])"
              :title="'你好，' + (user?.name || '') + '，我是 AI 智能助手'"
              :description="
                admin
                  ? '可以帮你查询实验室、空闲时段和设备情况。'
                  : '可以帮你查找空闲实验室、查看设备，并直接提交或取消预约。'
              "
            />
            <Prompts
              title="试试这样问"
              vertical
              :items="prompts"
              class="ai-prompts"
              @item-click="({ data }) => send(data.key)"
            />
          </div>
          <BubbleList
            v-else
            ref="listRef"
            class="ai-list"
            :items="bubbles"
            :roles="roles"
            :auto-scroll="true"
          />
        </div>

        <footer class="ai-footer">
          <Sender
            v-model:value="input"
            :loading="ai.busy"
            :auto-size="{ minRows: 1, maxRows: 4 }"
            placeholder="输入问题，Enter 发送，Shift + Enter 换行"
            @submit="send"
            @cancel="store.dispatch('ai/stop')"
          />
        </footer>
      </section>
    </Transition>
  </div>
</template>
