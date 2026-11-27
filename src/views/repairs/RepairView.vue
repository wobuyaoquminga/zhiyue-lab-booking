<script setup>
import { computed, onMounted, ref } from 'vue'
import { message } from 'ant-design-vue'
import { PlusOutlined } from '@ant-design/icons-vue'
import axios from '../../api.js'
import { timeLabel } from '../../display.js'

const tickets = ref([])
const labs = ref([])
const equipment = ref([])
const loading = ref(true)
const busy = ref(false)
const open = ref(false)
const selected = ref(null)
const form = ref({})
const category = ref('全部类别')
const faultCategories = ['设备故障', '设施故障', '环境问题', '其他']
const visible = computed(() => tickets.value.filter((item) => category.value === '全部类别' || item.faultCategory === category.value))
const labEquipment = computed(() => equipment.value.filter((item) => !form.value.labId || item.labId === form.value.labId))
const columns = [
  { title: '报修内容', dataIndex: 'title' },
  { title: '故障类别', dataIndex: 'faultCategory', width: 110 },
  { title: '实验室 / 设备', key: 'location', width: 220 },
  { title: '提交时间', key: 'createdAt', width: 155 },
  { title: '状态', dataIndex: 'status', width: 100 },
  { title: '操作', key: 'action', width: 80 },
]

onMounted(async () => {
  try {
    const [records, options] = await Promise.all([axios.get('/repairs'), axios.get('/repairs/options')])
    tickets.value = records.data
    labs.value = options.data.labs
    equipment.value = options.data.equipment
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    loading.value = false
  }
})

function newRepair() {
  form.value = { labId: undefined, equipmentId: undefined, faultCategory: '设备故障', title: '', description: '', clientKey: crypto.randomUUID?.() || Date.now() + '-' + Math.random().toString(36).slice(2) }
  open.value = true
}

function editRepair() {
  form.value = { id: selected.value.id, labId: selected.value.labId || undefined, equipmentId: selected.value.equipmentId || undefined, faultCategory: selected.value.faultCategory, title: selected.value.title, description: selected.value.description }
  selected.value = null
  open.value = true
}

async function submit() {
  if (busy.value) return
  if (!form.value.title?.trim() || !form.value.description?.trim()) return message.warning('请填写标题和故障描述')
  busy.value = true
  try {
    const address = form.value.id ? '/repairs/' + form.value.id + '/edit' : '/repairs'
    await axios.post(address, { ...form.value, title: form.value.title.trim(), description: form.value.description.trim() })
    tickets.value = (await axios.get('/repairs')).data
    open.value = false
    message.success(form.value.id ? '报修已修改' : '报修已提交')
  } catch {
    // 保留本次请求编号，用户重试不会重复创建记录。
  } finally {
    busy.value = false
  }
}

async function withdraw() {
  if (busy.value || !selected.value) return
  busy.value = true
  try {
    selected.value = (await axios.post('/repairs/' + selected.value.id + '/withdraw')).data
    tickets.value = (await axios.get('/repairs')).data
    message.success('报修已撤回')
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    busy.value = false
  }
}

async function showDetail(item) {
  try {
    selected.value = (await axios.get('/repairs/' + item.id)).data
  } catch {
    // 请求错误由 Axios 统一提示。
  }
}
</script>

<template>
  <main class="page">
    <div class="section-heading page-heading"><h1>设备报修</h1><a-button type="primary" @click="newRepair"><template #icon><PlusOutlined /></template>提交报修</a-button></div>
    <div class="filters"><a-select v-model:value="category" :options="['全部类别', ...faultCategories].map((value) => ({ value }))" /></div>
    <a-table class="paper-table" :columns="columns" :data-source="visible" row-key="id" :loading="loading" :scroll="{ x: 810 }" :pagination="{ pageSize: 8 }">
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'location'">{{ record.labName || '未指定实验室' }}{{ record.equipmentName ? ' · ' + record.equipmentName : '' }}</template>
        <template v-else-if="column.key === 'createdAt'">{{ timeLabel(record.createdAt) }}</template>
        <a-tag v-else-if="column.dataIndex === 'status'" :color="record.status === '已完成' ? 'green' : record.status === '已驳回' ? 'red' : record.status === '已撤回' ? 'default' : record.status === '处理中' ? 'blue' : 'gold'">{{ record.status }}</a-tag>
        <a-button v-else-if="column.key === 'action'" type="link" @click="showDetail(record)">查看</a-button>
      </template>
    </a-table>

    <a-drawer v-model:open="open" :title="form.id ? '修改设备报修' : '提交设备报修'" width="min(460px, 100vw)" root-class-name="paper-drawer" :closable="!busy" :mask-closable="!busy">
      <a-form id="repair-form" :model="form" layout="vertical" class="form-stack" @finish="submit">
        <a-form-item label="故障类别"><a-select v-model:value="form.faultCategory" :options="faultCategories.map((value) => ({ value }))" /></a-form-item>
        <a-form-item label="实验室（可选）"><a-select v-model:value="form.labId" allow-clear placeholder="选择实验室" :options="labs.map((item) => ({ value: item.id, label: item.name }))" @change="form.equipmentId = undefined" /></a-form-item>
        <a-form-item label="设备（可选）"><a-select v-model:value="form.equipmentId" allow-clear show-search option-filter-prop="label" placeholder="选择设备" :options="labEquipment.map((item) => ({ value: item.id, label: item.labName + ' · ' + item.name + '（' + item.code + '）' }))" /></a-form-item>
        <a-form-item label="报修标题"><a-input v-model:value="form.title" maxlength="100" placeholder="简要说明故障" /></a-form-item>
        <a-form-item label="故障描述"><a-textarea v-model:value="form.description" maxlength="1000" :rows="5" placeholder="说明故障现象、发生时间等" /></a-form-item>
      </a-form>
      <template #footer><a-space><a-button :disabled="busy" @click="open = false">取消</a-button><a-button type="primary" html-type="submit" form="repair-form" :loading="busy">{{ form.id ? '保存修改' : '提交报修' }}</a-button></a-space></template>
    </a-drawer>

    <a-drawer :open="!!selected" title="报修详情" width="min(500px, 100vw)" root-class-name="paper-drawer" @close="selected = null">
      <template v-if="selected">
        <a-tag :color="selected.status === '已完成' ? 'green' : selected.status === '已驳回' ? 'red' : selected.status === '已撤回' ? 'default' : selected.status === '处理中' ? 'blue' : 'gold'">{{ selected.status }}</a-tag>
        <h2 style="margin-top: 18px">{{ selected.title }}</h2>
        <dl class="info-grid"><dt>故障类别</dt><dd>{{ selected.faultCategory }}</dd><dt>实验室</dt><dd>{{ selected.labName || '未指定' }}</dd><dt>设备</dt><dd>{{ selected.equipmentName || '未指定' }}</dd><dt>提交时间</dt><dd>{{ timeLabel(selected.createdAt) }}</dd><dt>故障描述</dt><dd>{{ selected.description }}</dd><template v-if="selected.result"><dt>处理结果</dt><dd>{{ selected.result }}</dd></template></dl>
        <h3 class="repair-history-heading">处理记录</h3>
        <a-timeline><a-timeline-item v-for="event in selected.events" :key="event.id"><strong>{{ event.toStatus }}</strong> · {{ event.actorName }} · {{ timeLabel(event.createdAt) }}<p>{{ event.note }}</p></a-timeline-item></a-timeline>
        <a-space v-if="selected.status === '待处理'"><a-button @click="editRepair">修改</a-button><a-popconfirm title="确定撤回这条报修？记录仍会保留" ok-text="撤回" cancel-text="取消" @confirm="withdraw"><a-button danger :loading="busy">撤回</a-button></a-popconfirm></a-space>
      </template>
    </a-drawer>
  </main>
</template>
