<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { CalendarOutlined, CheckOutlined, CloseOutlined } from '@ant-design/icons-vue'
import dayjs from 'dayjs'
import axios from '../../api.js'
import { dateLabel, timeLabel } from '../../display.js'
import StatusTag from '../../components/StatusTag.vue'

const route = useRoute()
const router = useRouter()
const booking = ref(null)
const confirm = ref(false)
const busy = ref(false)
const loading = ref(true)
const canCancel = computed(
  () =>
    booking.value &&
    ['待审核', '已通过'].includes(booking.value.status) &&
    dayjs(booking.value.date + 'T' + booking.value.slot.split('–')[0]).isAfter(dayjs()),
)
const canEdit = computed(() => canCancel.value && booking.value.status === '待审核')
const canArchive = computed(
  () =>
    booking.value &&
    (['已取消', '已驳回', '已完成'].includes(booking.value.status) ||
      (booking.value.status === '已通过' &&
        !dayjs(booking.value.date + 'T' + booking.value.slot.split('–')[1]).isAfter(dayjs()))),
)
const archiveConfirm = ref(false)
const statusTitle = computed(
  () =>
    ({ 已通过: '审核通过', 已驳回: '审核驳回', 已取消: '已取消', 已完成: '已完成' })[
      booking.value?.status
    ],
)

onMounted(async () => {
  try {
    const response = await axios.get('/bookings/' + route.params.id)
    booking.value = response.data
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    loading.value = false
  }
})

async function cancelBooking() {
  if (busy.value) return
  busy.value = true
  try {
    const response = await axios.post('/bookings/' + booking.value.id + '/cancel')
    booking.value = response.data
    confirm.value = false
    message.success('预约已取消')
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    busy.value = false
  }
}
async function archiveBooking() {
  if (busy.value) return
  busy.value = true
  try {
    await axios.post('/bookings/' + booking.value.id + '/archive', {})
    message.success('已从我的预约移除')
    await router.replace('/bookings')
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <main class="page">
    <RouterLink to="/bookings" class="back-link">← 返回我的预约</RouterLink>
    <div class="section-heading page-heading">
      <h1>预约详情</h1>
      <a-space>
        <a-button
          v-if="canEdit"
          type="primary"
          @click="
            router.push({ path: '/labs/' + booking.labId + '/book', query: { edit: booking.id } })
          "
          >编辑预约</a-button
        >
        <a-button v-if="canCancel" danger @click="confirm = true">取消预约</a-button>
        <a-button v-if="canArchive" @click="archiveConfirm = true">移除记录</a-button>
      </a-space>
    </div>
    <a-spin :spinning="loading">
      <div v-if="booking" class="detail-grid booking-detail-grid">
        <a-card>
          <div class="detail-status">
            <h2>{{ booking.labName }}</h2>
            <StatusTag :status="booking.status" />
          </div>
          <dl class="info-grid">
            <dt>预约编号</dt>
            <dd>{{ booking.code }}</dd>
            <dt>使用时间</dt>
            <dd>
              {{ dateLabel(booking.date) }} {{ dayjs(booking.date).format('ddd') }}，{{
                booking.slot
              }}
            </dd>
            <dt>实验室位置</dt>
            <dd>{{ booking.location }}</dd>
            <dt>使用人数</dt>
            <dd>{{ booking.people }} 人</dd>
            <dt>用途</dt>
            <dd>{{ booking.purpose }}</dd>
            <dt>联系电话</dt>
            <dd>
              {{
                booking.phone.length > 7
                  ? booking.phone.slice(0, 3) + ' **** ' + booking.phone.slice(-4)
                  : booking.phone
              }}
            </dd>
            <template v-if="booking.reason"
              ><dt>驳回原因</dt>
              <dd>{{ booking.reason }}</dd></template
            >
          </dl>
        </a-card>
        <a-card class="progress-card">
          <h2>预约进度</h2>
          <div v-if="statusTitle" class="progress-item">
            <span class="lab-symbol"
              ><CheckOutlined
                v-if="booking.status === '已通过' || booking.status === '已完成'" /><CloseOutlined
                v-else
            /></span>
            <div>
              <span>{{ statusTitle }}</span>
              <p v-if="booking.updatedAt" class="muted">{{ timeLabel(booking.updatedAt) }}</p>
            </div>
          </div>
          <div class="progress-item">
            <span class="lab-symbol"><CalendarOutlined /></span>
            <div>
              <span>已提交</span>
              <p class="muted">{{ timeLabel(booking.createdAt) }}</p>
            </div>
          </div>
        </a-card>
      </div>
      <a-empty v-else-if="!loading" description="没有找到这条预约" />
    </a-spin>
    <a-modal
      v-model:open="confirm"
      title="取消这条预约？"
      centered
      :width="440"
      :closable="false"
      :mask-closable="!busy"
      :keyboard="!busy"
      cancel-text="保留预约"
      ok-text="确认取消"
      ok-type="default"
      :ok-button-props="{ danger: true }"
      :confirm-loading="busy"
      wrap-class-name="paper-modal"
      @ok="cancelBooking"
    >
      <p v-if="booking" class="muted">
        取消后，{{ dateLabel(booking.date) }} {{ booking.slot }} 的时段将释放。
      </p>
    </a-modal>
    <a-modal
      v-model:open="archiveConfirm"
      title="从我的预约移除"
      ok-text="确认移除"
      cancel-text="返回"
      :confirm-loading="busy"
      @ok="archiveBooking"
    >
      这条记录会从你的预约列表移除，管理端仍可查询历史。
    </a-modal>
  </main>
</template>
