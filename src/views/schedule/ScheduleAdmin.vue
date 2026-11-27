<script setup>
import { onMounted, ref, watch } from 'vue'
import dayjs from 'dayjs'
import { message } from 'ant-design-vue'
import axios from '../../api.js'

const names = ['周一', '周二', '周三', '周四', '周五', '周六', '周日']
const labs = ref([])
const labId = ref()
const weekly = ref([])
const closedDates = ref([])
const newClosedDate = ref(null)
const loading = ref(false)
const busy = ref(false)
const configured = ref(false)

async function load() {
  if (!labId.value) return
  loading.value = true
  try {
    const response = await axios.get('/admin/labs/' + labId.value + '/schedule')
    configured.value = response.data.configured
    weekly.value = response.data.weekly.map((day) => ({
      dayOfWeek: day.dayOfWeek,
      closed: !day.opensAt,
      opensAt: day.opensAt || '',
      closesAt: day.closesAt || '',
      slotsText: day.slots.join('、'),
    }))
    closedDates.value = response.data.closedDates.filter(
      (date) => !dayjs(date).isBefore(dayjs(), 'day'),
    )
  } catch {
    // Axios displays the server error.
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  try {
    labs.value = (await axios.get('/admin/labs')).data
    labId.value = labs.value[0]?.id
  } catch {
    // Axios displays the server error.
  }
})
watch(labId, load)

function addClosedDate() {
  if (!newClosedDate.value) return
  const date = newClosedDate.value.format('YYYY-MM-DD')
  if (!closedDates.value.includes(date)) closedDates.value.push(date)
  closedDates.value.sort()
  newClosedDate.value = null
}

async function save() {
  if (!labId.value || busy.value) return
  const payload = {
    weekly: weekly.value.map((day) => ({
      dayOfWeek: day.dayOfWeek,
      opensAt: day.closed ? null : day.opensAt.trim(),
      closesAt: day.closed ? null : day.closesAt.trim(),
      slots: day.closed
        ? []
        : day.slotsText
            .split(/[、,，\n]+/)
            .map((item) => item.trim())
            .filter(Boolean),
    })),
    closedDates: closedDates.value,
  }
  busy.value = true
  try {
    await axios.put('/admin/labs/' + labId.value + '/schedule', payload)
    message.success('开放时间与预约时段已保存')
    await load()
  } catch {
    // Axios displays validation or booking conflict details.
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <main>
    <div class="section-heading page-heading">
      <h1>开放时间与预约时段</h1>
      <a-button type="primary" :loading="busy" :disabled="!labId || loading" @click="save"
        >保存排期</a-button
      >
    </div>
    <a-card>
      <a-space direction="vertical" style="width: 100%">
        <label for="schedule-lab">实验室</label>
        <a-select
          id="schedule-lab"
          v-model:value="labId"
          style="width: min(420px, 100%)"
          :options="labs.map((lab) => ({ value: lab.id, label: lab.name + ' · ' + lab.code }))"
        />
        <a-alert
          v-if="labId && !configured"
          type="info"
          show-icon
          message="当前沿用原有每日时段，保存后启用下方每周排期"
        />
        <p class="muted">
          每个时段单独预约一组；相邻时段可用同一结束和开始时间。关闭日期优先于每周设置。
        </p>
      </a-space>
    </a-card>

    <a-spin :spinning="loading">
      <div v-if="weekly.length" style="display: grid; gap: 16px; margin-top: 20px">
        <a-card v-for="day in weekly" :key="day.dayOfWeek">
          <div class="section-heading" style="margin-bottom: 14px">
            <h2>{{ names[day.dayOfWeek - 1] }}</h2>
            <a-switch
              v-model:checked="day.closed"
              checked-children="关闭"
              un-checked-children="开放"
            />
          </div>
          <div
            v-if="!day.closed"
            style="
              display: grid;
              grid-template-columns: repeat(auto-fit, minmax(150px, 1fr));
              gap: 12px;
            "
          >
            <a-form-item label="开始营业">
              <a-input v-model:value="day.opensAt" placeholder="08:00" maxlength="5" />
            </a-form-item>
            <a-form-item label="结束营业">
              <a-input v-model:value="day.closesAt" placeholder="18:00" maxlength="5" />
            </a-form-item>
            <a-form-item label="可预约时段" style="grid-column: 1 / -1">
              <a-textarea
                v-model:value="day.slotsText"
                :rows="2"
                placeholder="08:00–10:00、10:00–12:00"
              />
            </a-form-item>
          </div>
          <p v-else class="muted">当天不接受预约</p>
        </a-card>
      </div>
    </a-spin>

    <a-card v-if="labId" title="临时关闭日期" style="margin-top: 20px">
      <a-space wrap>
        <a-date-picker
          v-model:value="newClosedDate"
          :disabled-date="
            (date) => date.isBefore(dayjs(), 'day') || date.isAfter(dayjs().add(90, 'day'), 'day')
          "
        />
        <a-button @click="addClosedDate">添加关闭日期</a-button>
      </a-space>
      <div style="margin-top: 14px">
        <a-tag
          v-for="date in closedDates"
          :key="date"
          closable
          @close="closedDates = closedDates.filter((item) => item !== date)"
        >
          {{ date }}
        </a-tag>
        <span v-if="!closedDates.length" class="muted">暂无临时关闭日期</span>
      </div>
    </a-card>
  </main>
</template>
