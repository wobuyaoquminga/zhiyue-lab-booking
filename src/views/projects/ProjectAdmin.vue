<script setup>
import { computed, onMounted, ref } from 'vue'
import { message, Modal } from 'ant-design-vue'
import axios from '../../api.js'

const projects = ref([])
const categories = ref([])
const labs = ref([])
const teachers = ref([])
const loading = ref(false)
const busy = ref(false)
const search = ref('')
const open = ref(false)
const categoryOpen = ref(false)
const form = ref({})
const categoryForm = ref({})
const visible = computed(() =>
  projects.value.filter((item) =>
    (item.name + item.code).toLowerCase().includes(search.value.trim().toLowerCase()),
  ),
)
const columns = [
  { title: '编号', dataIndex: 'code' },
  { title: '项目名称', dataIndex: 'name' },
  { title: '分类', dataIndex: 'categoryName' },
  { title: '实验室', dataIndex: 'labName' },
  { title: '指导教师', dataIndex: 'teacherName' },
  { title: '状态', key: 'status' },
  { title: '操作', key: 'action' },
]
const categoryColumns = [
  { title: '分类名称', dataIndex: 'name' },
  { title: '状态', key: 'status' },
  { title: '操作', key: 'action' },
]

async function load() {
  loading.value = true
  try {
    const [projectData, categoryData, labData, teacherData] = await Promise.all([
      axios.get('/admin/projects'),
      axios.get('/admin/project-categories'),
      axios.get('/admin/labs'),
      axios.get('/admin/project-teachers'),
    ])
    projects.value = projectData.data
    categories.value = categoryData.data
    labs.value = labData.data
    teachers.value = teacherData.data
  } catch {
    // Axios 显示错误。
  } finally {
    loading.value = false
  }
}
onMounted(load)

function edit(item) {
  form.value = item
    ? { ...item }
    : {
        code: '',
        name: '',
        categoryId: undefined,
        labId: undefined,
        teacherId: undefined,
        description: '',
      }
  open.value = true
}

async function save() {
  if (busy.value) return
  const item = form.value
  if (
    !item.code?.trim() ||
    !item.name?.trim() ||
    !item.categoryId ||
    !item.labId ||
    !item.teacherId
  ) {
    message.warning('请填写项目编号、名称、分类、实验室和指导教师')
    return
  }
  busy.value = true
  try {
    await axios.post('/admin/projects' + (item.id ? '/' + item.id : ''), {
      code: item.code.trim(),
      name: item.name.trim(),
      categoryId: item.categoryId,
      labId: item.labId,
      teacherId: item.teacherId,
      description: item.description?.trim() || '',
    })
    open.value = false
    message.success('项目已保存')
    await load()
  } catch {
    // Axios 显示错误。
  } finally {
    busy.value = false
  }
}

function editCategory(item) {
  categoryForm.value = item ? { ...item } : { name: '' }
  categoryOpen.value = true
}

async function saveCategory() {
  if (busy.value) return
  const item = categoryForm.value
  if (!item.name?.trim()) return message.warning('请填写分类名称')
  busy.value = true
  try {
    await axios.post('/admin/project-categories' + (item.id ? '/' + item.id : ''), {
      name: item.name.trim(),
    })
    categoryOpen.value = false
    message.success('分类已保存')
    await load()
  } catch {
    // Axios 显示错误。
  } finally {
    busy.value = false
  }
}

function deleteRecord(item, type) {
  Modal.confirm({
    title: `删除${type === 'projects' ? '项目' : '分类'}“${item.name}”？`,
    content: '删除后将清除这条记录，无法撤销。',
    okText: '确认删除',
    okType: 'danger',
    cancelText: '取消',
    async onOk() {
      try {
        await axios.post(`/admin/${type}/${item.id}/delete`, {})
        message.success('已删除')
        await load()
      } catch {
        // 请求错误由 Axios 统一提示。
      }
    },
  })
}
</script>

<template>
  <main>
    <div class="section-heading page-heading">
      <h1>实验项目管理</h1>
      <a-space>
        <a-button @click="editCategory()">新增分类</a-button>
        <a-button type="primary" @click="edit()">新增项目</a-button>
      </a-space>
    </div>
    <a-input
      v-model:value="search"
      allow-clear
      placeholder="搜索项目名称或编号"
      style="max-width: 320px; margin-bottom: 16px"
    />
    <a-table
      class="paper-table"
      :columns="columns"
      :data-source="visible"
      row-key="id"
      :loading="loading"
      :scroll="{ x: 900 }"
    >
      <template #bodyCell="{ column, record }">
        <a-tag v-if="column.key === 'status'" :color="record.archived ? 'default' : 'green'">{{
          record.archived ? '已归档' : '使用中'
        }}</a-tag>
        <a-space v-else-if="column.key === 'action'">
          <a-button type="link" :disabled="record.archived" @click="edit(record)">编辑</a-button>
          <a-button type="link" danger @click="deleteRecord(record, 'projects')">删除</a-button>
        </a-space>
      </template>
    </a-table>

    <h2 style="margin-top: 32px">项目分类</h2>
    <a-table
      class="paper-table"
      :columns="categoryColumns"
      :data-source="categories"
      row-key="id"
      :pagination="false"
      :loading="loading"
    >
      <template #bodyCell="{ column, record }">
        <a-tag v-if="column.key === 'status'" :color="record.archived ? 'default' : 'green'">{{
          record.archived ? '已归档' : '使用中'
        }}</a-tag>
        <a-space v-else-if="column.key === 'action'">
          <a-button type="link" :disabled="record.archived" @click="editCategory(record)"
            >编辑</a-button
          >
          <a-button type="link" danger @click="deleteRecord(record, 'project-categories')"
            >删除</a-button
          >
        </a-space>
      </template>
    </a-table>

    <a-drawer
      v-model:open="open"
      :title="form.id ? '编辑项目' : '新增项目'"
      width="min(480px, 100vw)"
      root-class-name="paper-drawer"
      :mask-closable="!busy"
    >
      <a-form id="project-form" :model="form" layout="vertical" class="form-stack" @finish="save">
        <a-form-item label="项目编号"
          ><a-input v-model:value="form.code" :maxlength="30"
        /></a-form-item>
        <a-form-item label="项目名称"
          ><a-input v-model:value="form.name" :maxlength="100"
        /></a-form-item>
        <a-form-item label="项目分类"
          ><a-select
            v-model:value="form.categoryId"
            :options="
              categories.filter((x) => !x.archived).map((x) => ({ value: x.id, label: x.name }))
            "
            show-search
            option-filter-prop="label"
        /></a-form-item>
        <a-form-item label="所属实验室"
          ><a-select
            v-model:value="form.labId"
            :options="labs.map((x) => ({ value: x.id, label: x.name }))"
            show-search
            option-filter-prop="label"
        /></a-form-item>
        <a-form-item label="指导教师"
          ><a-select
            v-model:value="form.teacherId"
            :options="teachers.map((x) => ({ value: x.id, label: `${x.name}（${x.account}）` }))"
            show-search
            option-filter-prop="label"
        /></a-form-item>
        <a-form-item label="项目说明"
          ><a-textarea v-model:value="form.description" :rows="4" :maxlength="600"
        /></a-form-item>
      </a-form>
      <template #footer
        ><a-space
          ><a-button :disabled="busy" @click="open = false">取消</a-button
          ><a-button type="primary" html-type="submit" form="project-form" :loading="busy"
            >保存</a-button
          ></a-space
        ></template
      >
    </a-drawer>
    <a-modal
      v-model:open="categoryOpen"
      :title="categoryForm.id ? '编辑分类' : '新增分类'"
      :confirm-loading="busy"
      @ok="saveCategory"
    >
      <a-form :model="categoryForm" layout="vertical" @finish="saveCategory">
        <a-form-item label="分类名称"
          ><a-input v-model:value="categoryForm.name" :maxlength="60" @press-enter="saveCategory"
        /></a-form-item>
      </a-form>
    </a-modal>
  </main>
</template>
