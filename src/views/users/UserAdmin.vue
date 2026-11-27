<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useStore } from 'vuex'
import { message } from 'ant-design-vue'
import { PlusOutlined } from '@ant-design/icons-vue'
import axios from '../../api.js'
import ListPager from '../../components/ListPager.vue'

const store = useStore()
const router = useRouter()
const users = ref([])
const search = ref('')
const roleFilter = ref('all')
const statusFilter = ref('all')
const page = ref(1)
const open = ref(false)
const deleting = ref(null)
const form = ref(null)
const busy = ref(false)
const loading = ref(false)
const roles = [
  { label: '学生', value: 'student' },
  { label: '教师', value: 'teacher' },
  { label: '管理员', value: 'admin' },
]
const colleges = ['计算机科学与技术学院', '生命科学学院', '化学学院', '理学院', '工程学院']
const columns = [
  { title: '账号', dataIndex: 'account', width: 170 },
  { title: '姓名', dataIndex: 'name', width: 130 },
  { title: '学院', dataIndex: 'college' },
  { title: '角色', key: 'role', width: 105 },
  { title: '状态', key: 'status', width: 105 },
  { title: '操作', key: 'action', width: 230 },
]
const filtered = computed(() =>
  users.value.filter((user) => {
    const keyword = search.value.trim().toLowerCase()
    return (
      [user.account, user.name, user.college].some((value) =>
        String(value || '')
          .toLowerCase()
          .includes(keyword),
      ) &&
      (roleFilter.value === 'all' || user.role === roleFilter.value) &&
      (statusFilter.value === 'all' || user.enabled === (statusFilter.value === 'enabled'))
    )
  }),
)
watch([search, roleFilter, statusFilter], () => {
  page.value = 1
})

async function loadUsers() {
  loading.value = true
  try {
    const response = await axios.get('/admin/users')
    users.value = response.data
    if (filtered.value.length <= (page.value - 1) * 5) page.value = Math.max(1, page.value - 1)
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    loading.value = false
  }
}
onMounted(loadUsers)

async function refreshAfterChange(id) {
  if (id === store.state.user?.id) {
    await store.dispatch('restoreSession')
    if (!store.state.user) {
      await router.replace('/login')
      return
    }
  }
  await loadUsers()
}

function editUser(user) {
  form.value = user
    ? {
        id: user.id,
        account: user.account,
        name: user.name,
        college: user.college,
        role: user.role,
      }
    : { account: '', name: '', college: colleges[0], role: 'student', password: '' }
  open.value = true
}

async function saveUser() {
  if (busy.value) return
  const user = form.value
  if (
    !user.name.trim() ||
    !user.college.trim() ||
    !user.role ||
    (!user.id && !user.account.trim())
  ) {
    return message.warning('请填写账号、姓名、学院和角色')
  }
  if (!user.id && !/^(?=.*[A-Za-z])(?=.*\d).{8,72}$/.test(user.password)) {
    return message.warning('密码至少 8 位并包含字母和数字')
  }
  busy.value = true
  try {
    const data = {
      name: user.name.trim(),
      college: user.college.trim(),
      role: user.role,
    }
    if (!user.id) {
      data.account = user.account.trim()
      data.password = user.password
    }
    await axios.post(user.id ? '/admin/users/' + user.id : '/admin/users', data)
    open.value = false
    message.success(user.id ? '账号已保存' : '账号已创建')
    await refreshAfterChange(user.id)
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    busy.value = false
  }
}

async function setStatus(user) {
  if (busy.value) return
  busy.value = true
  try {
    await axios.post('/admin/users/' + user.id + '/status', { enabled: !user.enabled })
    message.success(user.enabled ? '账号已停用' : '账号已启用')
    await refreshAfterChange(user.id)
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    busy.value = false
  }
}

async function deleteUser() {
  if (busy.value || !deleting.value) return
  busy.value = true
  try {
    const id = deleting.value.id
    await axios.post('/admin/users/' + id + '/delete', {})
    deleting.value = null
    message.success('账号已删除')
    await refreshAfterChange(id)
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
      <h1>用户管理</h1>
      <a-button type="primary" @click="editUser()"
        ><template #icon><PlusOutlined aria-hidden="true" /></template>新增账号</a-button
      >
    </div>
    <div class="filters">
      <a-input v-model:value="search" allow-clear placeholder="搜索账号、姓名或学院" />
      <a-select
        v-model:value="roleFilter"
        :options="[{ label: '全部角色', value: 'all' }, ...roles]"
      />
      <a-select
        v-model:value="statusFilter"
        :options="[
          { label: '全部状态', value: 'all' },
          { label: '已启用', value: 'enabled' },
          { label: '已停用', value: 'disabled' },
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
      :scroll="{ x: 940 }"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'role'">{{
          roles.find((role) => role.value === record.role)?.label || record.role
        }}</template>
        <a-tag v-else-if="column.key === 'status'" :color="record.enabled ? 'green' : 'default'">
          {{ record.enabled ? '已启用' : '已停用' }}
        </a-tag>
        <a-space v-else-if="column.key === 'action'" :size="0">
          <a-button type="link" :disabled="busy" @click="editUser(record)">编辑</a-button>
          <a-button type="link" :disabled="busy" @click="setStatus(record)">{{
            record.enabled ? '停用' : '启用'
          }}</a-button>
          <a-button type="link" danger :disabled="busy" @click="deleting = record">删除</a-button>
        </a-space>
      </template>
    </a-table>
    <ListPager v-model:current="page" :total="filtered.length" :size="5" />

    <a-drawer
      v-model:open="open"
      :title="form?.id ? '编辑账号' : '新增账号'"
      width="min(460px, 100vw)"
      root-class-name="paper-drawer"
      :mask-closable="!busy"
      :keyboard="!busy"
      :closable="!busy"
    >
      <a-form
        v-if="form"
        id="user-form"
        :model="form"
        layout="vertical"
        class="form-stack"
        @finish="saveUser"
      >
        <a-form-item label="账号" html-for="user-account">
          <a-input
            id="user-account"
            v-model:value="form.account"
            :disabled="!!form.id"
            :maxlength="40"
            placeholder="请输入学号、工号或管理员账号"
          />
        </a-form-item>
        <a-form-item label="姓名" html-for="user-name">
          <a-input
            id="user-name"
            v-model:value="form.name"
            :maxlength="40"
            placeholder="请输入姓名"
          />
        </a-form-item>
        <a-form-item label="学院" html-for="user-college">
          <a-select
            id="user-college"
            v-model:value="form.college"
            :options="colleges.map((value) => ({ value }))"
            show-search
            option-filter-prop="value"
          />
        </a-form-item>
        <a-form-item label="角色" html-for="user-role">
          <a-select id="user-role" v-model:value="form.role" :options="roles" />
        </a-form-item>
        <a-form-item v-if="!form.id" label="初始密码" html-for="user-password">
          <a-input-password
            id="user-password"
            v-model:value="form.password"
            autocomplete="new-password"
            placeholder="至少 8 位，包含字母和数字"
          />
        </a-form-item>
      </a-form>
      <template #footer>
        <a-space>
          <a-button :disabled="busy" @click="open = false">取消</a-button>
          <a-button type="primary" html-type="submit" form="user-form" :loading="busy">{{
            form?.id ? '保存修改' : '创建账号'
          }}</a-button>
        </a-space>
      </template>
    </a-drawer>
    <a-modal
      :open="!!deleting"
      title="删除账号？"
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
      @ok="deleteUser"
    >
      <p v-if="deleting" class="delete-lab-name">{{ deleting.name }}（{{ deleting.account }}）</p>
      <p class="muted">删除后，此账号将无法登录。</p>
    </a-modal>
  </main>
</template>
