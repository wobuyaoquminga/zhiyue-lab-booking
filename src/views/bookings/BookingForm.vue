<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { CheckOutlined, LeftOutlined, RightOutlined } from '@ant-design/icons-vue'
import dayjs from 'dayjs'
import axios from '../../api.js'
import { dateLabel } from '../../display.js'

const route = useRoute()
const router = useRouter()
const labId = Number(route.params.id)
const editId = Number(route.query.edit) || null
const original = ref(null)
const today = dayjs().startOf('day')
const tomorrow = today.add(1, 'day')
const queryDate = dayjs(route.query.date)
const date = ref(
  (route.query.date && queryDate.isValid() && !queryDate.isBefore(today)
    ? queryDate
    : tomorrow
  ).format('YYYY-MM-DD'),
)
const weekStart = ref(dayjs(date.value).subtract((dayjs(date.value).day() + 6) % 7, 'day'))
const week = computed(() =>
  Array.from({ length: 7 }, (_, index) => weekStart.value.add(index, 'day')),
)
const form = ref({ people: Number(route.query.people) || 4, phone: '', purpose: '' })
const slot = ref('')
const lab = ref(null)
const availability = ref({})
const busy = ref(false)
const loading = ref(true)
const loadingSlots = ref(true)
const success = ref(false)
const freeSlots = computed(() => {
  const options = [...(availability.value[date.value] || [])]
  if (
    original.value?.date === date.value &&
    dayjs(original.value.date + 'T' + original.value.slot.split('–')[0]).isAfter(dayjs()) &&
    !options.includes(original.value.slot)
  )
    options.push(original.value.slot)
  return options.sort()
})

async function loadAvailability() {
  const start = weekStart.value.format('YYYY-MM-DD')
  loadingSlots.value = true
  availability.value = {}
  try {
    const response = await axios.get('/labs/' + labId + '/availability', { params: { start } })
    if (start === weekStart.value.format('YYYY-MM-DD')) {
      availability.value = response.data
      if (!freeSlots.value.includes(slot.value)) {
        slot.value = freeSlots.value.includes(route.query.time)
          ? route.query.time
          : freeSlots.value[0] || ''
      }
    }
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    if (start === weekStart.value.format('YYYY-MM-DD')) loadingSlots.value = false
  }
}

function changeWeek(amount) {
  weekStart.value = weekStart.value.add(amount, 'week')
  const first = weekStart.value.isBefore(today) ? today : weekStart.value
  date.value = first.format('YYYY-MM-DD')
  slot.value = ''
  loadAvailability()
}

watch(date, () => {
  if (!freeSlots.value.includes(slot.value)) slot.value = freeSlots.value[0] || ''
})

onMounted(async () => {
  try {
    const response = await axios.get('/labs/' + labId)
    lab.value = response.data
    if (editId) {
      const { data } = await axios.get('/bookings/' + editId)
      if (
        data.labId !== labId ||
        data.status !== '待审核' ||
        !dayjs(data.date + 'T' + data.slot.split('–')[0]).isAfter(dayjs())
      ) {
        message.warning('只能修改尚未开始且待审核的预约')
        return router.replace('/bookings/' + editId)
      }
      original.value = data
      date.value = data.date
      weekStart.value = dayjs(data.date).subtract((dayjs(data.date).day() + 6) % 7, 'day')
      slot.value = data.slot
      form.value = { people: data.people, phone: data.phone, purpose: data.purpose }
    }
    if (form.value.people > lab.value.capacity) form.value.people = lab.value.capacity
    await loadAvailability()
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    loading.value = false
  }
})

async function submit() {
  if (busy.value) return
  if (!freeSlots.value.includes(slot.value)) return message.warning('请选择空闲时段')
  if (
    !Number.isInteger(form.value.people) ||
    form.value.people < 1 ||
    form.value.people > lab.value.capacity
  ) {
    return message.warning('使用人数须为 1 至 ' + lab.value.capacity + ' 的整数')
  }
  if (!/^[0-9+ -]{7,24}$/.test(form.value.phone.trim()) || !form.value.purpose.trim()) {
    return message.warning('请输入有效的联系电话和用途')
  }
  busy.value = true
  try {
    const response = await axios.post(editId ? '/bookings/' + editId + '/edit' : '/bookings', {
      ...form.value,
      labId,
      date: date.value,
      slot: slot.value,
      phone: form.value.phone.trim(),
      purpose: form.value.purpose.trim(),
    })
    if (editId) {
      message.success(response.data.message)
      await router.replace('/bookings/' + editId)
    } else if (response.data.message) success.value = true
  } catch (error) {
    if (error.response?.status === 409) await loadAvailability()
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <main class="page">
    <RouterLink :to="{ path: '/labs/' + labId, query: route.query }" class="back-link"
      >← 返回实验室详情</RouterLink
    >
    <div class="section-heading page-heading">
      <h1>{{ editId ? '编辑预约' : '预约实验室' }}</h1>
    </div>
    <a-spin :spinning="loading">
      <div v-if="lab && (!editId || original)" class="detail-grid booking-grid">
        <div class="booking-steps">
          <a-card>
            <div class="booking-date-header">
              <h2>选择日期</h2>
              <a-button
                :disabled="weekStart.add(6, 'day').isBefore(today.add(7, 'day'))"
                aria-label="上一周"
                @click="changeWeek(-1)"
                ><LeftOutlined
              /></a-button>
              <span class="muted">{{ dayjs(date).format('YYYY 年 M 月') }}</span>
              <a-button
                :disabled="weekStart.add(7, 'day').isAfter(today.add(90, 'day'))"
                aria-label="下一周"
                @click="changeWeek(1)"
                ><RightOutlined
              /></a-button>
            </div>
            <div class="booking-options booking-week">
              <a-button
                v-for="day in week"
                :key="day.format('YYYY-MM-DD')"
                :disabled="day.isBefore(today) || day.isAfter(today.add(90, 'day'))"
                :class="{ chosen: date === day.format('YYYY-MM-DD') }"
                @click="date = day.format('YYYY-MM-DD')"
              >
                <span>{{ day.format('ddd') }}</span><strong>{{ day.date() }}</strong>
              </a-button>
            </div>
          </a-card>
          <a-card>
            <div class="section-heading">
              <h2>选择时段</h2>
              <span class="muted">已划线时段不可选</span>
            </div>
            <a-spin :spinning="loadingSlots">
              <div class="booking-options">
                <a-button
                  v-for="time in freeSlots"
                  :key="time"
                  :class="{ chosen: time === slot }"
                  @click="slot = time"
                  >{{ time }}</a-button
                >
              </div>
            </a-spin>
          </a-card>
          <a-card class="booking-fields">
            <h2>预约信息</h2>
            <a-form id="booking-form" :model="form" layout="vertical" @finish="submit">
              <div class="form-pair">
                <a-form-item label="使用人数" html-for="people">
                  <a-input-number
                    id="people"
                    v-model:value.number="form.people"
                    :min="1"
                    :max="lab.capacity"
                    :precision="0"
                    :controls="false"
                    :formatter="(value) => (value ? value + ' 人' : '')"
                    :parser="(value) => value.replace(' 人', '')"
                    style="width: 100%"
                  />
                </a-form-item>
                <a-form-item label="联系电话" html-for="phone"
                  ><a-input
                    id="phone"
                    v-model:value="form.phone"
                    placeholder="请输入联系电话"
                    :maxlength="24"
                /></a-form-item>
              </div>
              <a-form-item label="用途" html-for="purpose"
                ><a-input
                  id="purpose"
                  v-model:value="form.purpose"
                  placeholder="如：数据库课程小组实验"
                  :maxlength="500"
              /></a-form-item>
            </a-form>
          </a-card>
        </div>
        <a-card class="booking-summary">
          <h2>预约确认</h2>
          <h3>{{ lab.name }}</h3>
          <dl class="info-grid">
            <dt>地点</dt>
            <dd>{{ lab.location }}</dd>
            <dt>日期</dt>
            <dd>{{ dateLabel(date) }} · {{ dayjs(date).format('ddd') }}</dd>
            <dt>时段</dt>
            <dd>{{ slot || '—' }}</dd>
            <dt>人数</dt>
            <dd>{{ form.people || '—' }} 人</dd>
          </dl>
          <a-button
            type="primary"
            html-type="submit"
            form="booking-form"
            :disabled="!slot || loadingSlots"
            :loading="busy"
            block
            >{{ editId ? '保存修改' : '提交预约' }}</a-button
          >
          <p class="muted">审核结果可在「我的预约」查看。</p>
        </a-card>
      </div>
      <a-empty v-else-if="!loading" description="实验室不存在或已移除" />
    </a-spin>
    <a-modal
      v-model:open="success"
      centered
      :width="450"
      :closable="false"
      :mask-closable="false"
      :keyboard="false"
      wrap-class-name="paper-modal"
    >
      <template #title>
        <div class="success-heading">
          <span class="lab-symbol"><CheckOutlined /></span>预约已提交
        </div>
      </template>
      <p class="muted">待管理员审核</p>
      <dl v-if="lab" class="info-grid">
        <dt>实验室</dt>
        <dd>{{ lab.name }}</dd>
        <dt>预约时段</dt>
        <dd>{{ dateLabel(date) }} {{ slot }}</dd>
      </dl>
      <template #footer>
        <a-space>
          <a-button @click="router.push('/labs/' + labId)">返回实验室</a-button>
          <a-button type="primary" @click="router.push('/bookings')">查看我的预约</a-button>
        </a-space>
      </template>
    </a-modal>
  </main>
</template>
