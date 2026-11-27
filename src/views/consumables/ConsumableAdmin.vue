<script setup>
import { computed, onMounted, ref } from 'vue'
import { message, Modal } from 'ant-design-vue'
import axios from '../../api.js'

const items = ref([])
const history = ref([])
const historyPage = ref(1)
const historyTotal = ref(0)
const loading = ref(false)
const busy = ref(false)
const search = ref('')
const categoryFilter = ref('全部类别')
const open = ref(false)
const movementOpen = ref(false)
const form = ref({})
const movement = ref({})
const categories = computed(() => [...new Set(items.value.map((item) => item.category))])
const visible = computed(() =>
  items.value.filter(
    (item) =>
      (item.name + item.code).toLowerCase().includes(search.value.trim().toLowerCase()) &&
      (categoryFilter.value === '全部类别' || item.category === categoryFilter.value),
  ),
)
const columns = [
  { title: '编号', dataIndex: 'code' },
  { title: '耗材名称', dataIndex: 'name' },
  { title: '类别', dataIndex: 'category' },
  { title: '库存', key: 'stock' },
  { title: '状态', key: 'status' },
  { title: '操作', key: 'action' },
]
const historyColumns = [
  { title: '时间', dataIndex: 'createdAt' },
  { title: '耗材', dataIndex: 'consumableName' },
  { title: '类型', key: 'direction' },
  { title: '数量', key: 'quantity' },
  { title: '变更后库存', dataIndex: 'stockAfter' },
  { title: '用途/原因', dataIndex: 'purpose' },
  { title: '操作人', dataIndex: 'actorName' },
]

async function load() {
  loading.value = true
  try {
    const [itemData, historyData] = await Promise.all([
      axios.get('/admin/consumables'),
      axios.get('/admin/consumables/history', { params: { page: historyPage.value } }),
    ])
    items.value = itemData.data
    history.value = historyData.data.items
    historyTotal.value = historyData.data.total
  } catch {
    // Axios 显示错误。
  } finally {
    loading.value = false
  }
}
onMounted(load)

async function changeHistoryPage(page) {
  historyPage.value = page
  loading.value = true
  try {
    const response = await axios.get('/admin/consumables/history', { params: { page } })
    history.value = response.data.items
    historyTotal.value = response.data.total
  } catch {
    // Axios 显示错误。
  } finally {
    loading.value = false
  }
}

function edit(item) {
  form.value = item ? { ...item } : { code: '', name: '', category: '', unit: '' }
  open.value = true
}

async function save() {
  if (busy.value) return
  const item = form.value
  if (!item.code?.trim() || !item.name?.trim() || !item.category?.trim() || !item.unit?.trim())
    return message.warning('请填写耗材编号、名称、类别和单位')
  busy.value = true
  try {
    await axios.post('/admin/consumables' + (item.id ? '/' + item.id : ''), {
      code: item.code.trim(),
      name: item.name.trim(),
      category: item.category.trim(),
      unit: item.unit.trim(),
    })
    open.value = false
    message.success('耗材已保存')
    await load()
  } catch {
    // Axios 显示错误。
  } finally {
    busy.value = false
  }
}

function move(item, direction) {
  movement.value = {
    requestId: crypto.randomUUID(),
    consumableId: item.id,
    direction,
    quantity: '1',
    purpose: '',
    name: item.name,
    unit: item.unit,
    stock: item.stock,
  }
  movementOpen.value = true
}

async function saveMovement() {
  if (busy.value) return
  const item = movement.value
  const input = item.quantity.trim()
  const quantity = Number(input)
  if (
    !/^\d+$/.test(input) ||
    !Number.isSafeInteger(quantity) ||
    quantity < 1 ||
    quantity > 2147483647
  )
    return message.warning('请输入有效的正整数数量')
  if (item.direction === 'OUT' && quantity > item.stock)
    return message.warning('出库数量不能超过当前库存')
  if (!item.purpose?.trim()) return message.warning('请填写用途或原因')
  busy.value = true
  try {
    await axios.post('/admin/consumables/movements', {
      requestId: item.requestId,
      consumableId: item.consumableId,
      direction: item.direction,
      quantity,
      purpose: item.purpose.trim(),
    })
    movementOpen.value = false
    message.success(item.direction === 'IN' ? '已入库' : '已出库')
    historyPage.value = 1
    await load()
  } catch {
    // 保留 requestId，网络异常后重试不会重复记账。
  } finally {
    busy.value = false
  }
}

function archive(item) {
  Modal.confirm({
    title: `归档耗材“${item.name}”？`,
    content: '归档后无法再出入库，历史流水仍会保留。',
    async onOk() {
      await axios.post(`/admin/consumables/${item.id}/archive`)
      message.success('已归档')
      historyPage.value = 1
      await load()
    },
  })
}
function deleteConsumable(item) {
  Modal.confirm({
    title: `删除耗材“${item.name}”？`,
    content: '此操作会清除该耗材及其全部出入库、归档流水，无法撤销。',
    okText: '确认删除',
    okType: 'danger',
    cancelText: '取消',
    async onOk() {
      try {
        await axios.post(`/admin/consumables/${item.id}/delete`, {})
        message.success('耗材及关联流水已删除')
        historyPage.value = 1
        await load()
      } catch {
        // Axios 显示错误。
      }
    },
  })
}
</script>

<template>
  <main>
    <div class="section-heading page-heading">
      <h1>耗材库存管理</h1>
      <a-button type="primary" @click="edit()">新增耗材</a-button>
    </div>
    <a-space style="margin-bottom: 16px">
      <a-input
        v-model:value="search"
        allow-clear
        placeholder="搜索耗材名称或编号"
        style="width: 300px"
      />
      <a-select
        v-model:value="categoryFilter"
        :options="['全部类别', ...categories].map((value) => ({ value }))"
        style="min-width: 160px"
      />
    </a-space>
    <a-table
      class="paper-table"
      :columns="columns"
      :data-source="visible"
      row-key="id"
      :loading="loading"
      :scroll="{ x: 750 }"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'stock'">{{ record.stock }} {{ record.unit }}</template>
        <a-tag v-else-if="column.key === 'status'" :color="record.archived ? 'default' : 'green'">{{
          record.archived ? '已归档' : '使用中'
        }}</a-tag>
        <a-space v-else-if="column.key === 'action'">
          <a-button type="link" :disabled="record.archived" @click="edit(record)">编辑</a-button>
          <a-button type="link" :disabled="record.archived" @click="move(record, 'IN')"
            >入库</a-button
          >
          <a-button type="link" :disabled="record.archived" @click="move(record, 'OUT')"
            >出库</a-button
          >
          <a-button type="link" danger :disabled="record.archived" @click="archive(record)"
            >归档</a-button
          >
          <a-button type="link" danger @click="deleteConsumable(record)">删除</a-button>
        </a-space>
      </template>
    </a-table>

    <h2 style="margin-top: 32px">出入库及归档流水</h2>
    <a-table
      class="paper-table"
      :columns="historyColumns"
      :data-source="history"
      row-key="id"
      :loading="loading"
      :scroll="{ x: 950 }"
      :pagination="{
        current: historyPage,
        pageSize: 20,
        total: historyTotal,
        showSizeChanger: false,
        onChange: changeHistoryPage,
      }"
    >
      <template #bodyCell="{ column, record }">
        <a-tag
          v-if="column.key === 'direction'"
          :color="{ IN: 'green', OUT: 'orange', ARCHIVE: 'default' }[record.direction]"
          >{{ { IN: '入库', OUT: '出库', ARCHIVE: '归档' }[record.direction] }}</a-tag
        >
        <template v-else-if="column.key === 'quantity'">{{
          record.direction === 'ARCHIVE' ? '—' : record.quantity + ' ' + record.unit
        }}</template>
      </template>
    </a-table>

    <a-drawer
      v-model:open="open"
      :title="form.id ? '编辑耗材' : '新增耗材'"
      width="min(440px, 100vw)"
      root-class-name="paper-drawer"
      :mask-closable="!busy"
    >
      <a-form
        id="consumable-form"
        :model="form"
        layout="vertical"
        class="form-stack"
        @finish="save"
      >
        <a-form-item label="耗材编号"
          ><a-input v-model:value="form.code" :maxlength="30"
        /></a-form-item>
        <a-form-item label="耗材名称"
          ><a-input v-model:value="form.name" :maxlength="80"
        /></a-form-item>
        <a-form-item label="耗材类别"
          ><a-input v-model:value="form.category" :maxlength="40" placeholder="例如：化学试剂"
        /></a-form-item>
        <a-form-item label="单位"
          ><a-input v-model:value="form.unit" :maxlength="20" placeholder="例如：瓶、盒、个"
        /></a-form-item>
        <p v-if="form.id">当前库存：{{ form.stock }} {{ form.unit }}。请通过出入库操作调整库存。</p>
      </a-form>
      <template #footer
        ><a-space
          ><a-button :disabled="busy" @click="open = false">取消</a-button
          ><a-button type="primary" html-type="submit" form="consumable-form" :loading="busy"
            >保存</a-button
          ></a-space
        ></template
      >
    </a-drawer>

    <a-modal
      v-model:open="movementOpen"
      :title="movement.direction === 'IN' ? '耗材入库' : '耗材出库'"
      :confirm-loading="busy"
      @ok="saveMovement"
    >
      <a-form :model="movement" layout="vertical" @finish="saveMovement">
        <p>{{ movement.name }}</p>
        <a-form-item label="数量"
          ><a-input
            id="movement-quantity"
            v-model:value="movement.quantity"
            inputmode="numeric"
            :maxlength="12"
            placeholder="输入正整数"
          />
          {{ movement.unit }}</a-form-item
        >
        <a-form-item label="用途或原因"
          ><a-textarea v-model:value="movement.purpose" :rows="3" :maxlength="200"
        /></a-form-item>
      </a-form>
    </a-modal>
  </main>
</template>
