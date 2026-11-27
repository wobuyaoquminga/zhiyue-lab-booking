<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useStore } from 'vuex'
import { message } from 'ant-design-vue'
import axios from '../../api.js'

const route = useRoute()
const router = useRouter()
const store = useStore()
const registering = computed(() => route.path === '/register')
const roles = [
  { label: '学生', value: 'student' },
  { label: '教师', value: 'teacher' },
  { label: '管理员', value: 'admin' },
]
const colleges = ['计算机科学与技术学院', '生命科学学院', '化学学院', '理学院', '工程学院']
const accountLabel = computed(
  () => ({ student: '学号', teacher: '工号', admin: '管理员账号' })[form.value.role],
)
const form = ref({
  role: 'student',
  account: '',
  password: '',
  name: '',
  college: colleges[0],
  remember: true,
})
const busy = ref(false)
watch(registering, () => {
  form.value = {
    role: 'student',
    account: '',
    password: '',
    name: '',
    college: colleges[0],
    remember: true,
  }
})

async function submit() {
  if (busy.value) return
  if (!form.value.account.trim() || !form.value.password) return message.warning('请输入账号和密码')
  if (
    registering.value &&
    (!form.value.name.trim() || !/^(?=.*[A-Za-z])(?=.*\d).{8,72}$/.test(form.value.password))
  ) {
    return message.warning('请输入姓名，密码至少 8 位并包含字母和数字')
  }
  busy.value = true
  try {
    if (registering.value) {
      const response = await axios.post('/auth/register', form.value)
      message.success(response.data.message)
      await router.push('/login')
    } else {
      await store.dispatch('login', form.value)
      await router.push(store.getters.isAdmin ? '/admin/stats' : '/home')
    }
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <a-layout class="auth-page">
    <a-layout-sider class="auth-hero" width="min(600px, 42vw)">
      <div class="brand"><span class="brand-mark" aria-hidden="true"></span>智约实验室</div>
      <div class="auth-copy">
        <h1>约一间实验室，<br />只需要一分钟。</h1>
        <p>全校 48 间实验室，实时空闲时段</p>
      </div>
      <small>© 2026 实验与设备管理处</small>
    </a-layout-sider>
    <a-layout-content class="auth-content">
      <a-form
        :model="form"
        layout="vertical"
        :class="['auth-form', { register: registering }]"
        @finish="submit"
      >
        <div class="brand auth-mobile-brand">
          <span class="brand-mark" aria-hidden="true"></span>智约实验室
        </div>
        <h1>{{ registering ? '创建账号' : '登录' }}</h1>
        <p class="muted">
          {{ registering ? '已有账号？' : '没有账号？' }}
          <RouterLink :to="registering ? '/login' : '/register'">{{
            registering ? '登录' : '注册'
          }}</RouterLink>
        </p>
        <div v-if="registering" class="role-buttons">
          <a-button
            v-for="role in roles.slice(0, 2)"
            :key="role.value"
            :class="{ chosen: form.role === role.value }"
            @click="form.role = role.value"
          >
            <strong>{{ role.label }}</strong>
            <span class="muted">{{
              role.value === 'student' ? '课程实验、自主实验' : '课程排课、科研项目'
            }}</span>
          </a-button>
        </div>
        <a-segmented v-else v-model:value="form.role" block :options="roles" class="login-roles" />
        <div :class="{ 'form-pair': registering }">
          <a-form-item v-if="registering" label="姓名" html-for="name">
            <a-input
              id="name"
              v-model:value="form.name"
              placeholder="演示学生甲"
              size="large"
              :maxlength="40"
            />
          </a-form-item>
          <a-form-item :label="accountLabel" html-for="account">
            <a-input
              id="account"
              v-model:value="form.account"
              :placeholder="form.role === 'student' ? 'demo-student' : accountLabel"
              autocomplete="username"
              size="large"
            />
          </a-form-item>
        </div>
        <a-form-item v-if="registering" label="学院" html-for="college">
          <a-select
            id="college"
            v-model:value="form.college"
            size="large"
            :options="colleges.map((value) => ({ value }))"
          />
        </a-form-item>
        <a-form-item :label="registering ? '设置密码' : '密码'" html-for="password">
          <a-input-password
            id="password"
            v-model:value="form.password"
            :visibility-toggle="false"
            :placeholder="registering ? '至少 8 位，含字母和数字' : '••••••••'"
            :autocomplete="registering ? 'new-password' : 'current-password'"
            size="large"
          />
        </a-form-item>
        <a-checkbox v-if="!registering" v-model:checked="form.remember" class="remember"
          >7 天内自动登录</a-checkbox
        >
        <a-button type="primary" html-type="submit" size="large" :loading="busy" block>{{
          registering ? '注册' : '登录'
        }}</a-button>
        <p v-if="registering" class="registration-note muted">管理员账号由系统统一分配</p>
      </a-form>
    </a-layout-content>
  </a-layout>
</template>
