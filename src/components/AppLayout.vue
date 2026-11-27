<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useStore } from 'vuex'
import {
  ExperimentOutlined,
  BellOutlined,
  BarChartOutlined,
  CheckOutlined,
  DesktopOutlined,
  TeamOutlined,
  CalendarOutlined,
  ProjectOutlined,
  ToolOutlined,
  InboxOutlined,
  RobotOutlined,
} from '@ant-design/icons-vue'
import axios from '../api.js'

const store = useStore()
const route = useRoute()
const router = useRouter()
const admin = computed(() => store.getters.isAdmin)
const user = computed(() => store.state.user)
const studentLinks = [
  { path: '/home', label: '首页' },
  { path: '/labs', label: '实验室' },
  { path: '/bookings', label: '我的预约' },
  { path: '/notices', label: '公告' },
  { path: '/repairs', label: '我的报修' },
]
const adminLinks = [
  { path: '/admin/stats', label: '数据统计', icon: BarChartOutlined },
  { path: '/admin/reviews', label: '预约审核', icon: CheckOutlined },
  { path: '/admin/labs', label: '实验室管理', icon: ExperimentOutlined },
  { path: '/admin/equipment', label: '设备管理', icon: DesktopOutlined },
  { path: '/admin/schedule', label: '开放时段', icon: CalendarOutlined },
  { path: '/admin/projects', label: '实验项目', icon: ProjectOutlined },
  { path: '/admin/repairs', label: '维修工单', icon: ToolOutlined },
  { path: '/admin/consumables', label: '耗材库存', icon: InboxOutlined },
  { path: '/admin/notices', label: '公告管理', icon: BellOutlined },
  { path: '/admin/users', label: '用户管理', icon: TeamOutlined },
  { path: '/admin/ai', label: 'AI 助手设置', icon: RobotOutlined },
]
const active = computed(() => route.meta.menu || route.path)

async function logout() {
  try {
    await axios.post('/auth/logout')
    store.commit('setUser', null)
    router.push('/login')
  } catch {
    // 请求错误已由 Axios 提示。
  }
}
</script>

<template>
  <a-layout :class="admin ? 'shell admin-shell' : 'shell student-shell'">
    <a-layout-sider v-if="admin" :width="228" theme="light" class="sidebar">
      <div class="brand"><span class="brand-mark" aria-hidden="true"></span>智约实验室</div>
      <a-menu mode="inline" :selected-keys="[active]" @click="({ key }) => router.push(key)">
        <a-menu-item v-for="link in adminLinks" :key="link.path">
          <template #icon><component :is="link.icon" /></template>{{ link.label }}
        </a-menu-item>
      </a-menu>
      <a-dropdown :trigger="['click']" class="account sidebar-account">
        <a-button type="text"
          ><a-avatar shape="square" :size="26">{{ user?.name[0] }}</a-avatar
          ><span class="account-name">{{ user?.name }}</span></a-button
        >
        <template #overlay
          ><a-menu @click="logout"
            ><a-menu-item key="logout">退出登录</a-menu-item></a-menu
          ></template
        >
      </a-dropdown>
    </a-layout-sider>
    <a-layout-header v-else class="topbar">
      <div class="brand"><span class="brand-mark" aria-hidden="true"></span>智约实验室</div>
      <a-menu mode="horizontal" :selected-keys="[active]" @click="({ key }) => router.push(key)">
        <a-menu-item v-for="link in studentLinks" :key="link.path">{{ link.label }}</a-menu-item>
      </a-menu>
      <a-button type="text" aria-label="公告" @click="router.push('/notices')"
        ><BellOutlined
      /></a-button>
      <a-dropdown :trigger="['click']" class="account">
        <a-button type="text"
          ><a-avatar :shape="active === '/home' ? 'circle' : 'square'" :size="30">{{
            user?.name[0]
          }}</a-avatar
          ><span class="account-name">{{ user?.name }}</span></a-button
        >
        <template #overlay
          ><a-menu @click="logout"
            ><a-menu-item key="logout">退出登录</a-menu-item></a-menu
          ></template
        >
      </a-dropdown>
    </a-layout-header>
    <a-layout-content :class="{ 'admin-content': admin }">
      <router-view :key="route.path" />
    </a-layout-content>
  </a-layout>
</template>
