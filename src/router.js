import { createRouter, createWebHistory } from 'vue-router'
import store from './store.js'
import AppLayout from './components/AppLayout.vue'
import AuthView from './views/auth/AuthView.vue'
import HomeView from './views/home/HomeView.vue'
import LabList from './views/labs/LabList.vue'
import LabDetail from './views/labs/LabDetail.vue'
import BookingForm from './views/bookings/BookingForm.vue'
import BookingList from './views/bookings/BookingList.vue'
import BookingDetail from './views/bookings/BookingDetail.vue'
import NoticeView from './views/notices/NoticeView.vue'
import ReviewView from './views/review/ReviewView.vue'
import LabAdmin from './views/lab-management/LabAdmin.vue'
import EquipmentAdmin from './views/equipment/EquipmentAdmin.vue'
import NoticeAdmin from './views/notices/NoticeAdmin.vue'

const router = createRouter({
  history: createWebHistory(),
  scrollBehavior: () => ({ top: 0 }),
  routes: [
    { path: '/login', component: AuthView, meta: { public: true } },
    { path: '/register', component: AuthView, meta: { public: true } },
    {
      path: '/',
      component: AppLayout,
      redirect: '/home',
      children: [
        { path: 'home', component: HomeView },
        { path: 'labs', component: LabList },
        { path: 'labs/:id', component: LabDetail, meta: { menu: '/labs' } },
        { path: 'labs/:id/book', component: BookingForm, meta: { menu: '/labs' } },
        { path: 'bookings', component: BookingList },
        { path: 'bookings/:id', component: BookingDetail, meta: { menu: '/bookings' } },
        { path: 'notices', component: NoticeView },
        { path: 'repairs', component: () => import('./views/repairs/RepairView.vue') },
      ],
    },
    {
      path: '/admin',
      component: AppLayout,
      redirect: '/admin/stats',
      meta: { admin: true },
      children: [
        { path: 'stats', component: () => import('./views/stats/StatsView.vue') },
        { path: 'reviews', component: ReviewView },
        { path: 'labs', component: LabAdmin },
        { path: 'equipment', component: EquipmentAdmin },
        { path: 'schedule', component: () => import('./views/schedule/ScheduleAdmin.vue') },
        { path: 'projects', component: () => import('./views/projects/ProjectAdmin.vue') },
        { path: 'repairs', component: () => import('./views/repairs/RepairAdmin.vue') },
        { path: 'consumables', component: () => import('./views/consumables/ConsumableAdmin.vue') },
        { path: 'notices', component: NoticeAdmin },
        { path: 'users', component: () => import('./views/users/UserAdmin.vue') },
        { path: 'ai', component: () => import('./views/ai-settings/AiSettings.vue') },
      ],
    },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

router.beforeEach(async (to) => {
  if (!store.state.sessionChecked) await store.dispatch('restoreSession')
  const user = store.state.user
  const isAdmin = store.getters.isAdmin
  if (to.meta.public) return user ? (isAdmin ? '/admin/stats' : '/home') : true
  if (!user) return '/login'
  if (to.meta.admin && !isAdmin) return '/home'
  if (!to.meta.admin && isAdmin) return '/admin/stats'
})

export default router
