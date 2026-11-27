<script setup>
import { onMounted, ref } from 'vue'
import { message } from 'ant-design-vue'
import axios from '../../api.js'

const form = ref({
  enabled: true,
  apiKey: '',
  clearApiKey: false,
  baseUrl: 'https://api.deepseek.com',
  model: 'deepseek-flash',
  temperature: 0.7,
  maxTokens: 2048,
  thinking: false,
})
const saved = ref(null)
const loading = ref(false)
const busy = ref(false)
const testing = ref(false)
const models = [
  { value: 'deepseek-flash', label: 'deepseek-flash（最新 Flash，推荐）' },
  { value: 'deepseek-v4-pro', label: 'deepseek-v4-pro（更强推理，价格更高）' },
]

function fill(data) {
  saved.value = data
  form.value = {
    enabled: data.enabled,
    apiKey: '',
    clearApiKey: false,
    baseUrl: data.baseUrl,
    model: data.model,
    temperature: data.temperature,
    maxTokens: data.maxTokens,
    thinking: data.thinking,
  }
}

onMounted(async () => {
  loading.value = true
  try {
    fill((await axios.get('/admin/ai/settings')).data)
  } catch {
    // Axios 已提示服务端错误。
  } finally {
    loading.value = false
  }
})

async function save() {
  if (busy.value) return
  if (!form.value.baseUrl.trim() || !form.value.model.trim()) {
    message.warning('请填写服务地址和模型名称')
    return
  }
  busy.value = true
  try {
    fill((await axios.put('/admin/ai/settings', form.value)).data)
    message.success('AI 助手设置已保存，立即生效')
  } catch {
    // Axios 已提示校验错误。
  } finally {
    busy.value = false
  }
}

async function test() {
  testing.value = true
  try {
    const response = await axios.post('/admin/ai/settings/test', null, { timeout: 60000 })
    message.success(response.data.message)
  } catch {
    // Axios 已提示连接失败原因。
  } finally {
    testing.value = false
  }
}
</script>

<template>
  <main>
    <div class="section-heading page-heading">
      <h1>AI 助手设置</h1>
      <a-space>
        <a-button :loading="testing" :disabled="!saved?.hasApiKey" @click="test">测试连接</a-button>
        <a-button type="primary" :loading="busy" :disabled="loading" @click="save"
          >保存设置</a-button
        >
      </a-space>
    </div>
    <a-spin :spinning="loading">
      <a-card>
        <a-form layout="vertical" style="max-width: 640px">
          <a-form-item label="启用 AI 助手">
            <a-switch
              v-model:checked="form.enabled"
              checked-children="启用"
              un-checked-children="关闭"
            />
          </a-form-item>
          <a-form-item
            label="DeepSeek API Key"
            extra="在 platform.deepseek.com 创建。保存后只显示掩码，留空表示不修改。"
          >
            <a-input-password
              v-model:value="form.apiKey"
              :placeholder="
                saved?.hasApiKey ? '已配置：' + saved.apiKeyMasked : '请输入 sk- 开头的 API Key'
              "
              autocomplete="new-password"
              maxlength="200"
            />
            <a-checkbox
              v-if="saved?.hasApiKey"
              v-model:checked="form.clearApiKey"
              style="margin-top: 8px"
              >清除已保存的 API Key</a-checkbox
            >
          </a-form-item>
          <a-form-item label="服务地址">
            <a-input
              v-model:value="form.baseUrl"
              placeholder="https://api.deepseek.com"
              maxlength="200"
            />
          </a-form-item>
          <a-form-item label="模型" extra="也可以直接输入 DeepSeek 官方文档中的其他模型名称">
            <a-auto-complete v-model:value="form.model" :options="models" maxlength="60" />
          </a-form-item>
          <a-form-item label="温度（0–2，越高回答越发散）">
            <a-input-number v-model:value.number="form.temperature" :min="0" :max="2" :step="0.1" />
          </a-form-item>
          <a-form-item label="单次回复最大 Token 数">
            <a-input-number
              v-model:value.number="form.maxTokens"
              :min="256"
              :max="8192"
              :step="256"
            />
          </a-form-item>
          <a-form-item
            label="思考模式"
            extra="开启后回答更严谨，但首字等待更久；日常查询和预约建议关闭"
          >
            <a-switch
              v-model:checked="form.thinking"
              checked-children="开启"
              un-checked-children="关闭"
            />
          </a-form-item>
        </a-form>
        <p v-if="saved?.updatedAt" class="muted">
          上次保存：{{ saved.updatedAt.replace('T', ' ') }}
        </p>
      </a-card>
    </a-spin>
  </main>
</template>
