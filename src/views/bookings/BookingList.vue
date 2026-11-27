<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import dayjs from 'dayjs'
import axios from '../../api.js'
import { dateLabel } from '../../display.js'
import ListPager from '../../components/ListPager.vue'
import StatusTag from '../../components/StatusTag.vue'

const router = useRouter()
const bookings = ref([])
const tab = ref('全部')
const page = ref(1)
const loading = ref(true)
const filtered = computed(() =>
  bookings.value.filter((item) => tab.value === '全部' || item.status === tab.value),
)
const columns = [
  { title: '实验室', dataIndex: 'labName' },
  { title: '预约日期', key: 'date', width: 190 },
  { title: '时间段', dataIndex: 'slot', width: 176 },
  { title: '人数', key: 'people', width: 104 },
  { title: '状态', key: 'status', width: 135 },
  { title: '操作', key: 'action', width: 127 },
]
watch(tab, () => {
  page.value = 1
})

onMounted(async () => {
  try {
    const response = await axios.get('/bookings')
    bookings.value = response.data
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
      <h1>我的预约</h1>
      <a-button type="primary" @click="router.push('/labs')">新建预约</a-button>
    </div>
    <a-tabs v-model:active-key="tab" class="paper-tabs">
      <a-tab-pane
        v-for="item in ['全部', '待审核', '已通过', '已驳回', '已取消']"
        :key="item"
        :tab="item"
      />
    </a-tabs>
    <a-table
      class="paper-table"
      :columns="columns"
      :data-source="filtered.slice((page - 1) * 8, page * 8)"
      row-key="id"
      :pagination="false"
      :loading="loading"
      :scroll="{ x: 730 }"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'date'"
          >{{ dateLabel(record.date) }} · {{ dayjs(record.date).format('ddd') }}</template
        >
        <template v-else-if="column.key === 'people'">{{ record.people }} 人</template>
        <StatusTag v-else-if="column.key === 'status'" :status="record.status" />
        <a-button
          v-else-if="column.key === 'action'"
          type="link"
          @click="router.push('/bookings/' + record.id)"
          >查看详情</a-button
        >
      </template>
    </a-table>
    <ListPager v-model:current="page" :total="filtered.length" :size="8" />
  </main>
</template>
