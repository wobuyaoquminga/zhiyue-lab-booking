<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { message } from 'ant-design-vue'
import dayjs from 'dayjs'
import Chart from 'chart.js/auto'
import axios from '../../api.js'

const dateRange = ref([dayjs().subtract(6, 'day'), dayjs()])
const stats = ref(null)
const canvas = ref(null)
const loading = ref(true)
let chart
const cards = computed(() => {
  if (!stats.value) return []
  const data = stats.value
  return [
    { label: '预约总量', value: data.total, change: data.totalChange },
    { label: '审核通过', value: data.approved, change: data.approvedChange },
    { label: '待审核', value: data.pending },
    {
      label: '平均使用率',
      value: data.usage + '%',
      change: (data.usageChange > 0 ? '+' : '') + data.usageChange + ' 个百分点',
    },
  ]
})

async function loadStats() {
  const [start, end] = dateRange.value
  if (end.diff(start, 'day') > 30) return message.warning('请选择 31 天以内的日期范围')
  loading.value = true
  try {
    const response = await axios.get('/admin/stats', {
      params: { start: start.format('YYYY-MM-DD'), end: end.format('YYYY-MM-DD') },
    })
    if (dateRange.value[0] !== start || dateRange.value[1] !== end) return
    stats.value = response.data
    await nextTick()
    if (!canvas.value) return
    chart?.destroy()
    chart = new Chart(canvas.value, {
      type: 'line',
      data: {
        labels: stats.value.trend.map((item) => dayjs(item.date).format('M/D')),
        datasets: [
          {
            label: '预约量',
            data: stats.value.trend.map((item) => item.count),
            borderColor: '#1F4FE0',
            backgroundColor: '#EDF2FF',
            pointBackgroundColor: '#FFFFFF',
            borderWidth: 3,
            pointRadius: 4,
            fill: true,
          },
        ],
      },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        animation: false,
        plugins: { legend: { display: false } },
        scales: {
          x: { grid: { display: false }, ticks: { color: '#515D70', maxTicksLimit: 10 } },
          y: {
            beginAtZero: true,
            grid: { color: '#E2E7EF' },
            ticks: { color: '#515D70', precision: 0, maxTicksLimit: 5 },
          },
        },
      },
    })
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    if (dateRange.value[0] === start && dateRange.value[1] === end) loading.value = false
  }
}
onMounted(loadStats)
watch(dateRange, (next, previous) => {
  if (next[1].diff(next[0], 'day') > 30) {
    message.warning('请选择 31 天以内的日期范围')
    dateRange.value = previous
    return
  }
  loadStats()
})
onBeforeUnmount(() => chart?.destroy())
</script>

<template>
  <main>
    <div class="section-heading page-heading">
      <h1>数据统计</h1>
      <a-range-picker
        v-model:value="dateRange"
        class="stats-range"
        separator="–"
        :allow-clear="false"
        format="M 月 D 日"
        :disabled-date="(date) => date.isAfter(dayjs(), 'day')"
      />
    </div>
    <a-spin :spinning="loading">
      <template v-if="stats">
        <div class="stats-top">
          <a-card v-for="card in cards" :key="card.label">
            <p class="muted">{{ card.label }}</p>
            <a-space align="center"
              ><h2 class="stat-number">{{ card.value }}</h2>
              <a-tag
                v-if="card.change && card.change !== '—'"
                :class="['status-tag', card.change.startsWith('-') ? 'red' : 'green']"
                >{{ card.change }}</a-tag
              >
            </a-space>
          </a-card>
        </div>
        <div class="stats-charts">
          <a-card>
            <div class="section-heading" style="align-items: start">
              <h2>预约趋势</h2>
              <a-tag class="chart-key">预约量</a-tag>
            </div>
            <div class="trend-chart">
              <canvas ref="canvas" role="img" aria-label="预约量趋势图"></canvas>
            </div>
          </a-card>
          <a-card>
            <h2>各类实验室使用率</h2>
            <div v-for="item in stats.categories" :key="item.name">
              <div class="section-heading">
                <span>{{ item.name }}</span><strong>{{ item.percent }}%</strong>
              </div>
              <a-progress
                :percent="item.percent"
                :show-info="false"
                stroke-color="#1F4FE0"
                trail-color="#EDF1F7"
              />
            </div>
          </a-card>
        </div>
        <p class="muted stats-note">使用率 = 已使用时长 ÷ 开放时长</p>
      </template>
    </a-spin>
  </main>
</template>
