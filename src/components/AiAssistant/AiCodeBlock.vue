<script setup>
// XMarkdown 把代码内容作为字符串数组传给 code 组件，这里拼成文本后交给 HighlightCode 高亮。
import { computed, h } from 'vue'
import { HighlightCode } from '@ant-design-x-vue/x-markdown'
import { CopyOutlined } from '@ant-design/icons-vue'
import { copyText } from './copyText.js'

defineOptions({ inheritAttrs: false })
const props = defineProps({ lang: String, block: Boolean, children: [String, Array] })
const text = computed(() =>
  Array.isArray(props.children) ? props.children.join('') : props.children || '',
)
const header = () =>
  h('div', { class: 'ai-code-header' }, [
    h('span', props.lang || 'text'),
    h('a', { onClick: () => copyText(text.value.trim()) }, [h(CopyOutlined), ' 复制']),
  ])
</script>

<template>
  <HighlightCode v-if="block" :lang="lang || 'plaintext'" :header="header" :children="text" />
  <code v-else class="ai-inline-code">{{ text }}</code>
</template>
