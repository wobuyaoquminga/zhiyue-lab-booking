<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import dayjs from 'dayjs'
import MarkdownIt from 'markdown-it'
import axios from '../../api.js'
import { dateLabel } from '../../display.js'

const router = useRouter()
const markdown = new MarkdownIt({ html: false, breaks: true })
const notices = ref([])
const search = ref('')
const selectedId = ref(null)
const loading = ref(true)
const filtered = computed(() =>
  notices.value.filter((item) => item.title.includes(search.value.trim())),
)
const current = computed(
  () => filtered.value.find((item) => item.id === selectedId.value) || filtered.value[0],
)

onMounted(async () => {
  try {
    const response = await axios.get('/notices')
    notices.value = response.data
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <main class="page">
    <div class="section-heading page-heading">
      <h1>公告</h1>
      <a-input
        v-model:value="search"
        allow-clear
        size="large"
        placeholder="搜索公告"
        style="width: 260px"
      />
    </div>
    <a-spin :spinning="loading">
      <div v-if="current" class="notice-grid">
        <a-list bordered :data-source="filtered" class="notice-list">
          <template #renderItem="{ item }">
            <a-list-item>
              <a-button
                type="text"
                :class="{ selected: current.id === item.id }"
                @click="selectedId = item.id"
              >
                <span>{{ item.title }}</span><span class="muted">{{
                  dateLabel(item.publishedAt)
                }}</span>
              </a-button>
            </a-list-item>
          </template>
        </a-list>
        <a-card class="notice-reader">
          <h2>{{ current.title }}</h2>
          <p class="muted">
            {{ dayjs(current.publishedAt).format('YYYY 年 M 月 D 日') }}　·　实验与设备管理处
          </p>
          <div class="notice-body" v-html="markdown.render(current.body)"></div>
          <a-button v-if="current.labId" @click="router.push('/labs/' + current.labId)">{{
            current.labId === 3 ? '查看化学实验室' : '查看实验室'
          }}</a-button>
        </a-card>
      </div>
      <a-empty v-else-if="!loading" description="没有符合条件的公告" />
    </a-spin>
  </main>
</template>
