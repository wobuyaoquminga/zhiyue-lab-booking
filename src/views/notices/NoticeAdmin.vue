<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { message } from 'ant-design-vue'
import { PlusOutlined } from '@ant-design/icons-vue'
import axios from '../../api.js'
import { timeLabel } from '../../display.js'
import ListPager from '../../components/ListPager.vue'
import StatusTag from '../../components/StatusTag.vue'

const notices = ref([])
const search = ref('')
const status = ref('全部状态')
const page = ref(1)
const open = ref(false)
const form = ref({ title: '', body: '' })
const busy = ref(false)
const loading = ref(true)
const columns = [
  { title: '公告标题', dataIndex: 'title' },
  { title: '发布时间', key: 'date', width: 190 },
  { title: '状态', key: 'status', width: 118 },
  { title: '发布人', dataIndex: 'author', width: 110 },
  { title: '操作', key: 'action', width: 220 },
]
const filtered = computed(() =>
  notices.value.filter(
    (item) =>
      item.title.includes(search.value.trim()) &&
      (status.value === '全部状态' || item.status === status.value),
  ),
)
watch([search, status], () => {
  page.value = 1
})

async function loadNotices() {
  loading.value = true
  try {
    const response = await axios.get('/admin/notices')
    notices.value = response.data
    if (filtered.value.length <= (page.value - 1) * 6) page.value = Math.max(1, page.value - 1)
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    loading.value = false
  }
}
onMounted(loadNotices)

function editNotice(item) {
  form.value = item ? { id: item.id, title: item.title, body: item.body } : { title: '', body: '' }
  open.value = true
}

async function formatText(format) {
  const textarea = document.getElementById('notice-body')
  const start = textarea.selectionStart
  const end = textarea.selectionEnd
  const content = form.value.body.slice(start, end)
  let formatted = content
  if (format === 'bold') formatted = '**' + (content || '粗体文字') + '**'
  if (format === 'italic') formatted = '*' + (content || '斜体文字') + '*'
  if (format === 'list')
    formatted =
      '\n' +
      (content || '列表项')
        .split('\n')
        .map((line) => '- ' + line)
        .join('\n')
  if (format === 'link') formatted = '[' + (content || '链接文字') + '](https://)'
  const body = form.value.body.slice(0, start) + formatted + form.value.body.slice(end)
  if (body.length > 10000) return message.warning('公告正文最多 10000 字')
  form.value.body = body
  await nextTick()
  textarea.focus()
  textarea.setSelectionRange(start, start + formatted.length)
}

async function saveNotice(published) {
  if (busy.value) return
  const { id, title, body } = form.value
  if (!title.trim() || !body.trim()) return message.warning('请填写公告标题和正文')
  busy.value = true
  try {
    await axios.post(id ? '/admin/notices/' + id : '/admin/notices', {
      title: title.trim(),
      body: body.trim(),
      published,
    })
    open.value = false
    message.success(published ? '公告已发布' : '草稿已保存')
    await loadNotices()
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    busy.value = false
  }
}

async function changeStatus(item) {
  if (busy.value) return
  busy.value = true
  try {
    const published = item.status === '草稿'
    await axios.post('/admin/notices/' + item.id + '/status', { published })
    message.success(published ? '公告已发布' : '公告已撤回')
    await loadNotices()
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    busy.value = false
  }
}
async function deleteNotice(item) {
  if (busy.value) return
  busy.value = true
  try {
    await axios.post('/admin/notices/' + item.id + '/delete', {})
    message.success('公告已删除')
    await loadNotices()
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <main>
    <div class="section-heading page-heading">
      <h1>公告管理</h1>
      <a-button type="primary" @click="editNotice()"
        ><template #icon><PlusOutlined aria-hidden="true" /></template>新建公告</a-button
      >
    </div>
    <div class="filters">
      <a-input v-model:value="search" allow-clear placeholder="搜索公告标题" />
      <a-select
        v-model:value="status"
        :options="['全部状态', '已发布', '草稿'].map((value) => ({ value }))"
      />
    </div>
    <a-table
      class="paper-table"
      :columns="columns"
      :data-source="filtered.slice((page - 1) * 6, page * 6)"
      row-key="id"
      :pagination="false"
      :loading="loading"
      :scroll="{ x: 720 }"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'date'">{{ timeLabel(record.publishedAt) }}</template>
        <StatusTag v-else-if="column.key === 'status'" :status="record.status" />
        <a-space v-else-if="column.key === 'action'">
          <a-button type="link" @click="editNotice(record)">编辑</a-button>
          <a-button
            type="link"
            :danger="record.status === '已发布'"
            :disabled="busy"
            @click="changeStatus(record)"
          >
            {{ record.status === '已发布' ? '撤回' : '发布' }}
          </a-button>
          <a-popconfirm
            :title="
              record.status === '已发布'
                ? '删除后用户将无法查看此公告，且无法恢复。'
                : '删除后将清除这条草稿，无法恢复。'
            "
            ok-text="确认删除"
            cancel-text="取消"
            :ok-button-props="{ danger: true }"
            @confirm="deleteNotice(record)"
          >
            <a-button type="link" danger :disabled="busy">删除</a-button>
          </a-popconfirm>
        </a-space>
      </template>
    </a-table>
    <ListPager v-model:current="page" :total="filtered.length" :size="6" />

    <a-drawer
      v-model:open="open"
      title="发布公告"
      width="min(460px, 100vw)"
      root-class-name="paper-drawer"
      :mask-closable="!busy"
      :keyboard="!busy"
      :closable="!busy"
    >
      <a-form :model="form" layout="vertical" class="form-stack">
        <a-form-item label="公告标题" html-for="notice-title"
          ><a-input
            id="notice-title"
            v-model:value="form.title"
            placeholder="请输入公告标题"
            :maxlength="120"
        /></a-form-item>
        <a-form-item label="公告正文" html-for="notice-body">
          <div class="notice-editor">
            <a-space :size="0">
              <a-button
                size="small"
                type="text"
                aria-label="粗体"
                @mousedown.prevent
                @click="formatText('bold')"
                ><b>B</b></a-button
              >
              <a-button size="small" type="text" @mousedown.prevent @click="formatText('italic')"
                >斜体</a-button
              >
              <a-button size="small" type="text" @mousedown.prevent @click="formatText('list')"
                >列表</a-button
              >
              <a-button size="small" type="text" @mousedown.prevent @click="formatText('link')"
                >链接</a-button
              >
            </a-space>
            <a-textarea
              id="notice-body"
              v-model:value="form.body"
              :bordered="false"
              placeholder="请输入公告正文"
              :maxlength="10000"
            />
          </div>
        </a-form-item>
      </a-form>
      <template #footer>
        <a-space
          ><a-button :disabled="busy" @click="saveNotice(false)">保存草稿</a-button
          ><a-button type="primary" :loading="busy" @click="saveNotice(true)"
            >立即发布</a-button
          ></a-space
        >
      </template>
    </a-drawer>
  </main>
</template>
