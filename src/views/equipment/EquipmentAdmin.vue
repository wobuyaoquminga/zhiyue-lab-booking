<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { message } from 'ant-design-vue'
import { PlusOutlined } from '@ant-design/icons-vue'
import axios from '../../api.js'
import { equipmentStatuses } from '../../display.js'
import ListPager from '../../components/ListPager.vue'
import StatusTag from '../../components/StatusTag.vue'

const equipment = ref([])
const categories = ref([])
const labs = ref([])
const search = ref('')
const labId = ref(0)
const status = ref('全部状态')
const categoryId = ref(0)
const page = ref(1)
const open = ref(false)
const categoryOpen = ref(false)
const categoryForm = ref({ name: '' })
const form = ref({})
const busy = ref(false)
const loading = ref(true)
const columns = [
  { title: '设备名称', dataIndex: 'name' },
  { title: '资产编号', dataIndex: 'code', width: 155 },
  { title: '所属实验室', dataIndex: 'labName', width: 230 },
  { title: '设备分类', dataIndex: 'categoryName', width: 120 },
  { title: '数量', key: 'quantity', width: 84 },
  { title: '状态', key: 'status', width: 102 },
  { title: '操作', key: 'action', width: 138 },
]
const filtered = computed(() =>
  equipment.value.filter(
    (item) =>
      (item.name + item.code).toLowerCase().includes(search.value.trim().toLowerCase()) &&
      (!labId.value || item.labId === labId.value) &&
      (!categoryId.value ||
        (categoryId.value === -1 && item.categoryId == null) ||
        item.categoryId === categoryId.value) &&
      (status.value === '全部状态' || item.status === status.value),
  ),
)
const labOptions = computed(() => labs.value.map((lab) => ({ value: lab.id, label: lab.name })))
const categoryOptions = computed(() =>
  categories.value.map((item) => ({ value: item.id, label: item.name })),
)
watch([search, labId, categoryId, status], () => {
  page.value = 1
})

onMounted(async () => {
  try {
    const [data, labData, categoryData] = await Promise.all([
      axios.get('/admin/equipment'),
      axios.get('/admin/labs'),
      axios.get('/admin/equipment-categories'),
    ])
    equipment.value = data.data
    labs.value = labData.data
    categories.value = categoryData.data
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    loading.value = false
  }
})

function editEquipment(item) {
  form.value = item
    ? { ...item }
    : {
        name: '',
        code: '',
        labId: undefined,
        categoryId: undefined,
        quantity: 1,
        status: '正常',
        notes: '',
      }
  open.value = true
}

async function saveEquipment() {
  if (busy.value) return
  const item = form.value
  if (
    !item.name.trim() ||
    !item.code.trim() ||
    !item.labId ||
    (!item.id && !item.categoryId) ||
    !Number.isInteger(item.quantity) ||
    item.quantity <= 0
  ) {
    return message.warning(
      item.id
        ? '请填写设备名称、编号、所属实验室和有效数量'
        : '请填写设备名称、编号、分类、所属实验室和有效数量',
    )
  }
  busy.value = true
  try {
    const address = item.id ? '/admin/equipment/' + item.id : '/admin/equipment'
    await axios.post(address, {
      name: item.name.trim(),
      code: item.code.trim(),
      labId: item.labId,
      categoryId: item.categoryId ?? null,
      quantity: item.quantity,
      status: item.status,
      notes: item.notes,
    })
    open.value = false
    message.success(item.id ? '设备已保存' : '设备已创建')
    const response = await axios.get('/admin/equipment')
    equipment.value = response.data
    if (filtered.value.length <= (page.value - 1) * 5) page.value = Math.max(1, page.value - 1)
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    busy.value = false
  }
}

async function deleteEquipment(item) {
  if (busy.value) return
  busy.value = true
  try {
    await axios.post('/admin/equipment/' + item.id + '/delete')
    equipment.value = (await axios.get('/admin/equipment')).data
    page.value = Math.min(page.value, Math.max(1, Math.ceil(filtered.value.length / 5)))
    message.success('设备已删除，历史报修记录仍保留')
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    busy.value = false
  }
}

function editCategory(item) {
  categoryForm.value = item ? { ...item } : { name: '' }
  categoryOpen.value = true
}

async function saveCategory() {
  const name = categoryForm.value.name.trim()
  if (!name) return message.warning('请输入分类名称')
  if (busy.value) return
  busy.value = true
  try {
    const id = categoryForm.value.id
    await axios.post('/admin/equipment-categories' + (id ? '/' + id : ''), { name })
    categories.value = (await axios.get('/admin/equipment-categories')).data
    categoryOpen.value = false
    message.success('分类已保存')
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    busy.value = false
  }
}

async function deleteCategory(item) {
  if (busy.value) return
  busy.value = true
  try {
    await axios.post('/admin/equipment-categories/' + item.id + '/delete')
    categories.value = (await axios.get('/admin/equipment-categories')).data
    if (categoryId.value === item.id) categoryId.value = 0
    if (categoryForm.value.id === item.id) categoryForm.value = { name: '' }
    message.success('分类已删除')
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <main>
    <div class="section-heading page-heading">
      <h1>设备管理</h1>
      <a-space
        ><a-button @click="editCategory()">管理分类</a-button
        ><a-button type="primary" @click="editEquipment()"
          ><template #icon><PlusOutlined aria-hidden="true" /></template>新增设备</a-button
        ></a-space
      >
    </div>
    <div class="filters">
      <a-input v-model:value="search" allow-clear placeholder="搜索设备名称或资产编号" />
      <a-select
        v-model:value="labId"
        :options="[{ value: 0, label: '全部实验室' }, ...labOptions]"
      />
      <a-select
        v-model:value="status"
        :options="['全部状态', ...equipmentStatuses].map((value) => ({ value }))"
      />
      <a-select
        v-model:value="categoryId"
        :options="[
          { value: 0, label: '全部分类' },
          { value: -1, label: '未分类' },
          ...categoryOptions,
        ]"
      />
    </div>
    <a-table
      class="paper-table"
      :columns="columns"
      :data-source="filtered.slice((page - 1) * 5, page * 5)"
      row-key="id"
      :pagination="false"
      :loading="loading"
      :scroll="{ x: 880 }"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'quantity'">{{ record.quantity }} 台</template>
        <StatusTag v-else-if="column.key === 'status'" :status="record.status" />
        <a-space v-else-if="column.key === 'action'"
          ><a-button type="link" @click="editEquipment(record)">编辑</a-button
          ><a-popconfirm
            title="删除该设备？历史报修记录将保留"
            ok-text="删除"
            cancel-text="取消"
            @confirm="deleteEquipment(record)"
            ><a-button danger type="link">删除</a-button></a-popconfirm
          ></a-space
        >
      </template>
    </a-table>
    <ListPager v-model:current="page" :total="filtered.length" :size="5" />

    <a-drawer
      v-model:open="open"
      :title="form.id ? '编辑设备' : '新增设备'"
      width="min(460px, 100vw)"
      root-class-name="paper-drawer"
      :mask-closable="!busy"
      :keyboard="!busy"
      :closable="!busy"
    >
      <a-form
        id="equipment-form"
        :model="form"
        layout="vertical"
        class="form-stack"
        @finish="saveEquipment"
      >
        <a-form-item label="设备名称" html-for="equipment-name"
          ><a-input
            id="equipment-name"
            v-model:value="form.name"
            placeholder="请输入设备名称"
            :maxlength="80"
        /></a-form-item>
        <a-form-item label="资产编号" html-for="equipment-code"
          ><a-input
            id="equipment-code"
            v-model:value="form.code"
            placeholder="请输入资产编号"
            :maxlength="30"
        /></a-form-item>
        <a-form-item label="所属实验室" html-for="equipment-lab"
          ><a-select
            id="equipment-lab"
            v-model:value="form.labId"
            placeholder="选择实验室"
            :options="labOptions"
            show-search
            option-filter-prop="label"
        /></a-form-item>
        <a-form-item label="设备分类" html-for="equipment-category"
          ><a-select
            id="equipment-category"
            v-model:value="form.categoryId"
            :placeholder="form.id ? '未分类（可保留）' : '选择设备分类'"
            :options="categoryOptions"
        /></a-form-item>
        <div class="form-pair">
          <a-form-item label="数量" html-for="equipment-quantity"
            ><a-input-number
              id="equipment-quantity"
              v-model:value.number="form.quantity"
              :min="1"
              :precision="0"
              :controls="false"
              :placeholder="'设备数量'"
          /></a-form-item>
          <a-form-item label="状态" html-for="equipment-status"
            ><a-select
              id="equipment-status"
              v-model:value="form.status"
              :options="equipmentStatuses.map((value) => ({ value }))"
          /></a-form-item>
        </div>
        <a-form-item
          v-if="form.id || form.status === '维护中'"
          label="维护备注"
          html-for="equipment-notes"
          ><a-textarea
            id="equipment-notes"
            v-model:value="form.notes"
            placeholder="填写维护备注"
            :rows="3"
            :maxlength="600"
        /></a-form-item>
      </a-form>
      <template #footer>
        <a-space
          ><a-button :disabled="busy" @click="open = false">取消</a-button
          ><a-button type="primary" html-type="submit" form="equipment-form" :loading="busy">{{
            form.id ? '保存修改' : '创建设备'
          }}</a-button></a-space
        >
      </template>
    </a-drawer>
    <a-modal v-model:open="categoryOpen" title="设备分类" :footer="null" :width="480">
      <a-list :data-source="categories" size="small">
        <template #renderItem="{ item }"
          ><a-list-item
            ><span>{{ item.name }}</span
            ><template #actions
              ><a-button type="link" @click="editCategory(item)">编辑</a-button
              ><a-popconfirm
                title="确定删除该分类？"
                ok-text="删除"
                cancel-text="取消"
                @confirm="deleteCategory(item)"
                ><a-button type="link" danger>删除</a-button></a-popconfirm
              ></template
            ></a-list-item
          ></template
        >
      </a-list>
      <a-form :model="categoryForm" layout="inline" style="margin-top: 16px" @finish="saveCategory"
        ><a-form-item
          ><a-input
            v-model:value="categoryForm.name"
            maxlength="40"
            placeholder="新分类名称" /></a-form-item
        ><a-form-item
          ><a-button type="primary" html-type="submit" :loading="busy">{{
            categoryForm.id ? '保存分类' : '新增分类'
          }}</a-button></a-form-item
        ></a-form
      >
    </a-modal>
  </main>
</template>
