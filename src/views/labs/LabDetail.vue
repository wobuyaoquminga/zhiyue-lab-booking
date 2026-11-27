<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import dayjs from 'dayjs'
import axios from '../../api.js'
import { dateLabel } from '../../display.js'
import StatusTag from '../../components/StatusTag.vue'
import { sampleLabPhoto } from './labPhotos.js'

const route = useRoute()
const router = useRouter()
const lab = ref(null)
const availability = ref({})
const loading = ref(true)

onMounted(async () => {
  try {
    const address = '/labs/' + route.params.id
    const [detail, free] = await Promise.all([
      axios.get(address),
      axios.get(address + '/availability', {
        params: { start: dayjs().add(1, 'day').format('YYYY-MM-DD'), days: 3 },
      }),
    ])
    lab.value = detail.data
    availability.value = free.data
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <main class="page">
    <RouterLink :to="{ path: '/labs', query: route.query }" class="back-link"
      >← 返回实验室列表</RouterLink
    >
    <a-spin :spinning="loading">
      <template v-if="lab">
        <div class="section-heading page-heading">
          <h1>{{ lab.name }}</h1>
          <StatusTag :status="lab.status" />
        </div>
        <p class="muted" style="margin-bottom: 24px">
          {{ lab.location }}　·　{{ lab.capacity }} 人　·　{{
            lab.schedule?.configured ? '按每周排期开放' : '每日 ' + lab.hours
          }}
        </p>
        <div class="detail-grid">
          <div>
            <div class="lab-photo">
              <a-image
                :src="lab.photo || sampleLabPhoto(lab)"
                :alt="lab.photo ? lab.name : lab.category + '实验室照片'"
                width="100%"
                height="100%"
              />
            </div>
            <section class="lab-detail-section">
              <h2>开放时间</h2>
              <div v-for="day in lab.schedule?.weekly || []" :key="day.dayOfWeek" class="muted">
                {{ ['周一', '周二', '周三', '周四', '周五', '周六', '周日'][day.dayOfWeek - 1] }}：
                {{
                  day.opensAt
                    ? day.opensAt + '–' + day.closesAt + ' · ' + day.slots.join('、')
                    : '关闭'
                }}
              </div>
            </section>
            <section class="lab-detail-section">
              <h2>设备配置</h2>
              <a-space wrap v-if="lab.equipment.length">
                <a-tag v-for="item in lab.equipment" :key="item.name" class="equipment-tag"
                  >{{ item.name }} × {{ item.quantity }}</a-tag
                >
              </a-space>
              <p v-else class="muted">暂无设备</p>
            </section>
            <section class="lab-detail-section">
              <h2>使用须知</h2>
              <p class="muted">{{ lab.notes || '请遵守实验室现场规定。' }}</p>
            </section>
          </div>
          <a-card>
            <h2>近期空闲</h2>
            <div class="availability">
              <div v-for="(slots, date) in availability" :key="date">
                <span class="muted">{{ dateLabel(date) }}</span><span>{{
                  slots.slice(0, 2).join('、') || '暂无空闲时段'
                }}</span>
              </div>
            </div>
            <a-button
              type="primary"
              block
              :disabled="lab.status !== '开放中'"
              @click="router.push({ path: '/labs/' + lab.id + '/book', query: route.query })"
              >预约实验室</a-button
            >
          </a-card>
        </div>
      </template>
      <a-empty v-else-if="!loading" description="实验室不存在或已移除" />
    </a-spin>
  </main>
</template>
