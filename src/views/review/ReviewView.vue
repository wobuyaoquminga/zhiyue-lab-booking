<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { message } from 'ant-design-vue'
import dayjs from 'dayjs'
import { CheckOutlined, DownOutlined } from '@ant-design/icons-vue'
import axios from '../../api.js'
import { dateLabel, timeLabel } from '../../display.js'
import ListPager from '../../components/ListPager.vue'
import StatusTag from '../../components/StatusTag.vue'

const reviews = ref([])
const labs = ref([])
const tab = ref('待审核')
const search = ref('')
const labId = ref(0)
const date = ref(null)
const page = ref(1)
const selected = ref(null)
const rejecting = ref(false)
const reopening = ref(false)
const history = ref([])
const historyLoading = ref(false)
const canReopen = computed(
  () =>
    selected.value &&
    !selected.value.archived &&
    ['已通过', '已驳回'].includes(selected.value.status) &&
    dayjs(selected.value.date + 'T' + selected.value.slot.split('–')[0]).isAfter(dayjs()),
)
const reason = ref('')
const busy = ref(false)
const loading = ref(true)
const columns = [
  { title: '申请人', dataIndex: 'applicant', width: 127 },
  { title: '实验室', dataIndex: 'labName' },
  { title: '使用时间', key: 'date', width: 230 },
  { title: '人数', key: 'people', width: 75 },
  { title: '状态', key: 'status', width: 104 },
  { title: '操作', key: 'action', width: 100 },
]
const filtered = computed(() =>
  reviews.value.filter(
    (item) =>
      (tab.value === '全部' || item.status === tab.value) &&
      (item.applicant + item.code).toLowerCase().includes(search.value.trim().toLowerCase()) &&
      (!labId.value || item.labId === labId.value) &&
      (!date.value || item.date === date.value.format('YYYY-MM-DD')),
  ),
)
watch([tab, search, labId, date], () => {
  page.value = 1
})

onMounted(async () => {
  try {
    const [response, labResponse] = await Promise.all([
      axios.get('/admin/reviews'),
      axios.get('/admin/labs'),
    ])
    reviews.value = response.data
    labs.value = labResponse.data
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    loading.value = false
  }
})

async function openReview(record) {
  selected.value = record
  reason.value = ''
  history.value = []
  historyLoading.value = true
  try {
    const { data } = await axios.get('/admin/reviews/' + record.id + '/history')
    if (selected.value?.id === record.id) history.value = data
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    if (selected.value?.id === record.id) historyLoading.value = false
  }
}

async function review(approved) {
  if (busy.value) return
  if (!approved && !reason.value.trim()) return message.warning('请输入驳回原因')
  busy.value = true
  try {
    await axios.post('/admin/reviews/' + selected.value.id, {
      approved,
      reason: approved ? null : reason.value.trim(),
    })
    const response = await axios.get('/admin/reviews')
    reviews.value = response.data
    if (filtered.value.length <= (page.value - 1) * 8) page.value = Math.max(1, page.value - 1)
    rejecting.value = false
    selected.value = null
    message.success(approved ? '预约已通过' : '预约已驳回')
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    busy.value = false
  }
}
async function reopen() {
  if (busy.value) return
  if (!reason.value.trim()) return message.warning('请输入复审原因')
  busy.value = true
  try {
    await axios.post('/admin/reviews/' + selected.value.id + '/reopen', {
      reason: reason.value.trim(),
    })
    const { data } = await axios.get('/admin/reviews')
    reviews.value = data
    reopening.value = false
    selected.value = null
    message.success('已退回待审核')
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <main>
    <div class="section-heading page-heading"><h1>预约审核</h1></div>
    <a-tabs v-model:active-key="tab" class="paper-tabs">
      <a-tab-pane v-for="item in ['待审核', '已通过', '已驳回', '全部']" :key="item" :tab="item" />
    </a-tabs>
    <div class="filters">
      <a-input v-model:value="search" allow-clear placeholder="搜索申请人或预约编号" />
      <a-select
        v-model:value="labId"
        :options="[
          { value: 0, label: '全部实验室' },
          ...labs.map((item) => ({ value: item.id, label: item.name })),
        ]"
      />
      <a-date-picker
        v-model:value="date"
        placeholder="预约日期"
        :style="{ width: date ? '140px' : '104px' }"
        ><template #suffixIcon><DownOutlined /></template
      ></a-date-picker>
    </div>
    <a-table
      class="paper-table"
      :columns="columns"
      :data-source="filtered.slice((page - 1) * 8, page * 8)"
      row-key="id"
      :pagination="false"
      :loading="loading"
      :scroll="{ x: 790 }"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'date'"
          >{{ dateLabel(record.date) }} · {{ record.slot }}</template
        >
        <template v-else-if="column.key === 'people'">{{ record.people }} 人</template>
        <StatusTag v-else-if="column.key === 'status'" :status="record.status" />
        <a-button v-else-if="column.key === 'action'" type="link" @click="openReview(record)">{{
          record.status === '待审核' ? '审核' : '查看'
        }}</a-button>
      </template>
    </a-table>
    <ListPager v-model:current="page" :total="filtered.length" :size="8" />

    <a-drawer
      :open="!!selected"
      title="预约详情"
      width="min(460px, 100vw)"
      root-class-name="paper-drawer"
      :mask-closable="!busy"
      :keyboard="!busy"
      @close="!busy && (selected = null)"
    >
      <template v-if="selected">
        <StatusTag :status="selected.status" />
        <h2 style="margin-top: 20px">{{ selected.labName }}</h2>
        <dl class="info-grid">
          <dt>预约编号</dt>
          <dd>{{ selected.code }}</dd>
          <dt>申请人</dt>
          <dd>
            {{ selected.applicant }} · {{ selected.applicantRole === 'teacher' ? '教师' : '学生' }}
          </dd>
          <dt>提交时间</dt>
          <dd>{{ timeLabel(selected.createdAt) }}</dd>
          <dt>使用时间</dt>
          <dd>{{ dateLabel(selected.date) }} {{ selected.slot }}</dd>
          <dt>使用人数</dt>
          <dd>{{ selected.people }} 人</dd>
          <dt>用途</dt>
          <dd>{{ selected.purpose }}</dd>
          <template v-if="selected.reason"
            ><dt>驳回原因</dt>
            <dd>{{ selected.reason }}</dd></template
          >
        </dl>
        <h3>审批历史</h3>
        <a-spin :spinning="historyLoading">
          <a-timeline v-if="history.length">
            <a-timeline-item v-for="item in history" :key="item.id">
              <strong>{{ item.fromStatus }} → {{ item.toStatus }}</strong>
              <div>{{ item.reviewer || '历史记录' }} · {{ timeLabel(item.reviewedAt) }}</div>
              <div v-if="item.reason">{{ item.reason }}</div>
            </a-timeline-item>
          </a-timeline>
          <p v-else-if="!historyLoading" class="muted">暂无审批记录</p>
        </a-spin>
        <a-alert
          v-if="selected.status === '待审核'"
          message="所选时段无冲突"
          type="success"
          show-icon
          class="review-conflict"
          ><template #icon><CheckOutlined /></template
        ></a-alert>
      </template>
      <template v-if="selected?.status === '待审核'" #footer>
        <a-space
          ><a-button danger :disabled="busy" @click="rejecting = true">驳回</a-button
          ><a-button type="primary" :loading="busy && !rejecting" @click="review(true)"
            >通过预约</a-button
          ></a-space
        >
      </template>
      <template v-else-if="canReopen" #footer>
        <a-button @click="reopening = true">退回待审核</a-button>
      </template>
    </a-drawer>
    <a-modal
      v-model:open="rejecting"
      title="驳回预约"
      centered
      :width="452"
      :closable="false"
      :mask-closable="!busy"
      :keyboard="!busy"
      cancel-text="返回"
      ok-text="确认驳回"
      ok-type="default"
      :ok-button-props="{ danger: true }"
      :confirm-loading="busy"
      wrap-class-name="paper-modal reject-modal"
      @ok="review(false)"
    >
      <a-form layout="vertical">
        <a-form-item label="驳回原因" html-for="reason">
          <a-textarea
            id="reason"
            v-model:value="reason"
            placeholder="请输入原因，申请人可在预约详情查看"
            :maxlength="500"
            :rows="4"
          />
        </a-form-item>
      </a-form>
    </a-modal>
    <a-modal
      v-model:open="reopening"
      title="退回待审核"
      ok-text="确认复审"
      cancel-text="返回"
      :confirm-loading="busy"
      @ok="reopen"
    >
      <a-textarea v-model:value="reason" placeholder="请输入复审原因" :maxlength="500" :rows="4" />
    </a-modal>
  </main>
</template>
