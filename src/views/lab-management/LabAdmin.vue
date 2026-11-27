<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { message } from 'ant-design-vue'
import { PlusOutlined, UploadOutlined } from '@ant-design/icons-vue'
import axios from '../../api.js'
import { categories, labStatuses } from '../../display.js'
import ListPager from '../../components/ListPager.vue'
import StatusTag from '../../components/StatusTag.vue'

const labs = ref([])
const search = ref('')
const category = ref('全部分类')
const status = ref('全部状态')
const page = ref(1)
const form = ref(null)
const open = ref(false)
const deleting = ref(null)
const busy = ref(false)
const loading = ref(true)
const imageName = ref('')
const readingImage = ref(false)
const columns = [
  { title: '实验室', dataIndex: 'name' },
  { title: '位置', dataIndex: 'location', width: 200 },
  { title: '容量', key: 'capacity', width: 92 },
  { title: '状态', key: 'status', width: 114 },
  { title: '操作', key: 'action', width: 182 },
]
const filtered = computed(() =>
  labs.value.filter(
    (item) =>
      (item.name + item.code).toLowerCase().includes(search.value.trim().toLowerCase()) &&
      (category.value === '全部分类' || item.category === category.value) &&
      (status.value === '全部状态' || item.status === status.value),
  ),
)
watch([search, category, status], () => {
  page.value = 1
})

async function loadLabs() {
  loading.value = true
  try {
    const response = await axios.get('/admin/labs')
    labs.value = response.data
    if (filtered.value.length <= (page.value - 1) * 5) page.value = Math.max(1, page.value - 1)
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    loading.value = false
  }
}
onMounted(loadLabs)

async function editLab(item) {
  if (busy.value || readingImage.value) return
  if (item) {
    busy.value = true
    try {
      const response = await axios.get('/labs/' + item.id)
      const { id, name, code, category, location, capacity, status, notes, photo } = response.data
      form.value = {
        id,
        name,
        code,
        category,
        location,
        capacity,
        status,
        notes,
        photo: photo || null,
      }
      imageName.value = photo ? code + ' · 已上传' : ''
    } catch {
      return
    } finally {
      busy.value = false
    }
  } else {
    form.value = {
      name: '',
      code: '',
      category: undefined,
      location: '',
      capacity: null,
      status: '暂停预约',
      notes: '',
      photo: null,
    }
    imageName.value = ''
  }
  open.value = true
}

function selectPhoto(file) {
  if (
    !['image/png', 'image/jpeg', 'image/webp'].includes(file.type) ||
    file.size > 2 * 1024 * 1024
  ) {
    message.warning('请选择不超过 2 MB 的 PNG、JPG 或 WebP 图片')
    return false
  }
  readingImage.value = true
  const reader = new FileReader()
  reader.onload = () => {
    form.value.photo = reader.result
    imageName.value = file.name
  }
  reader.onerror = () => message.error('无法读取图片')
  reader.onloadend = () => {
    readingImage.value = false
  }
  reader.readAsDataURL(file)
  return false
}

async function saveLab() {
  if (busy.value || readingImage.value) return
  const item = form.value
  if (
    !item.name.trim() ||
    !item.code.trim() ||
    !item.category ||
    !item.location.trim() ||
    !Number.isInteger(item.capacity) ||
    item.capacity <= 0
  )
    return message.warning('请填写名称、编号、分类、位置和有效容量')
  busy.value = true
  try {
    const address = item.id ? '/admin/labs/' + item.id : '/admin/labs'
    await axios.post(address, {
      ...item,
      name: item.name.trim(),
      code: item.code.trim(),
      location: item.location.trim(),
    })
    open.value = false
    message.success(item.id ? '实验室已保存' : '实验室已创建')
    await loadLabs()
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    busy.value = false
  }
}

async function deleteLab() {
  if (busy.value) return
  busy.value = true
  try {
    await axios.post('/admin/labs/' + deleting.value.id + '/delete')
    deleting.value = null
    message.success('实验室已删除')
    await loadLabs()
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
      <h1>实验室管理</h1>
      <a-button type="primary" @click="editLab()"
        ><template #icon><PlusOutlined aria-hidden="true" /></template>新增实验室</a-button
      >
    </div>
    <div class="filters">
      <a-input v-model:value="search" allow-clear placeholder="搜索实验室名称或编号" />
      <a-select
        v-model:value="category"
        :options="['全部分类', ...categories].map((value) => ({ value }))"
      />
      <a-select
        v-model:value="status"
        :options="['全部状态', ...labStatuses].map((value) => ({ value }))"
      />
    </div>
    <a-table
      class="paper-table"
      :columns="columns"
      :data-source="filtered.slice((page - 1) * 5, page * 5)"
      row-key="id"
      :pagination="false"
      :loading="loading"
      :scroll="{ x: 760 }"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'capacity'">{{ record.capacity }} 人</template>
        <StatusTag v-else-if="column.key === 'status'" :status="record.status" />
        <a-space v-else-if="column.key === 'action'">
          <a-button type="link" @click="editLab(record)">编辑</a-button>
          <a-button type="link" danger @click="deleting = record">删除</a-button>
        </a-space>
      </template>
    </a-table>
    <ListPager v-model:current="page" :total="filtered.length" :size="5" />

    <a-drawer
      v-model:open="open"
      :title="form?.id ? '编辑实验室' : '新增实验室'"
      width="min(460px, 100vw)"
      root-class-name="paper-drawer"
      :mask-closable="!busy && !readingImage"
      :keyboard="!busy && !readingImage"
      :closable="!busy && !readingImage"
    >
      <a-form
        v-if="form"
        id="lab-form"
        :model="form"
        layout="vertical"
        class="form-stack"
        @finish="saveLab"
      >
        <a-form-item label="实验室名称" html-for="lab-name"
          ><a-input
            id="lab-name"
            v-model:value="form.name"
            placeholder="请输入实验室名称"
            :maxlength="80"
        /></a-form-item>
        <div class="form-pair">
          <a-form-item label="房间编号" html-for="lab-code"
            ><a-input
              id="lab-code"
              v-model:value="form.code"
              placeholder="如 A-302"
              :maxlength="24"
          /></a-form-item>
          <a-form-item label="分类" html-for="lab-category"
            ><a-select
              id="lab-category"
              v-model:value="form.category"
              placeholder="选择分类"
              :options="categories.map((value) => ({ value }))"
          /></a-form-item>
        </div>
        <div class="form-pair">
          <a-form-item label="位置" html-for="lab-location"
            ><a-input
              id="lab-location"
              v-model:value="form.location"
              placeholder="楼栋与楼层"
              :maxlength="80"
          /></a-form-item>
          <a-form-item label="容量" html-for="lab-capacity"
            ><a-input-number
              id="lab-capacity"
              v-model:value.number="form.capacity"
              placeholder="最大人数"
              :min="1"
              :precision="0"
              :controls="false"
          /></a-form-item>
        </div>
        <a-form-item label="预约状态" html-for="lab-status"
          ><a-select
            id="lab-status"
            v-model:value="form.status"
            :options="labStatuses.map((value) => ({ value }))"
        /></a-form-item>
        <a-form-item label="实验室图片">
          <div class="upload-zone">
            <a-space>
              <a-upload
                :before-upload="selectPhoto"
                :show-upload-list="false"
                :disabled="readingImage"
                accept=".png,.jpg,.jpeg,.webp"
              >
                <a-button type="link" :loading="readingImage"
                  ><template #icon><UploadOutlined /></template
                  >{{ form.photo ? '替换图片' : '上传图片' }}</a-button
                >
              </a-upload>
              <span v-if="imageName" class="muted">{{ imageName }}</span>
            </a-space>
          </div>
        </a-form-item>
        <a-form-item label="使用须知" html-for="lab-notes"
          ><a-textarea
            id="lab-notes"
            v-model:value="form.notes"
            placeholder="填写实验室使用要求"
            :rows="2"
            :maxlength="600"
        /></a-form-item>
      </a-form>
      <template #footer>
        <a-space>
          <a-button :disabled="busy || readingImage" @click="open = false">取消</a-button>
          <a-button
            type="primary"
            html-type="submit"
            form="lab-form"
            :loading="busy"
            :disabled="readingImage"
            >{{ form?.id ? '保存修改' : '创建实验室' }}</a-button
          >
        </a-space>
      </template>
    </a-drawer>
    <a-modal
      :open="!!deleting"
      title="删除实验室？"
      centered
      :width="440"
      :closable="false"
      :mask-closable="!busy"
      :keyboard="!busy"
      cancel-text="取消"
      ok-text="确认删除"
      ok-type="default"
      :ok-button-props="{ danger: true }"
      :confirm-loading="busy"
      wrap-class-name="paper-modal"
      @cancel="!busy && (deleting = null)"
      @ok="deleteLab"
    >
      <p v-if="deleting" class="delete-lab-name">{{ deleting.name }}</p>
      <p class="muted">删除后，该实验室将从预约列表移除。</p>
    </a-modal>
  </main>
</template>
