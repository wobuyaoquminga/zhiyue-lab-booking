<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { DesktopOutlined, ExperimentOutlined } from '@ant-design/icons-vue'
import axios from '../../api.js'
import { categories } from '../../display.js'
import ListPager from '../../components/ListPager.vue'
import StatusTag from '../../components/StatusTag.vue'
import { sampleLabPhoto, uploadedLabPhoto } from './labPhotos.js'

const route = useRoute()
const labs = ref([])
const category = ref(route.query.category || '全部')
const search = ref('')
const building = ref('全部楼栋')
const availability = ref(route.query.time ? '仅看可预约' : '所有状态')
const page = ref(1)
const loading = ref(true)
const buildings = computed(() => [
  '全部楼栋',
  ...new Set(labs.value.map((lab) => lab.location.split(' ')[0])),
])
const filtered = computed(() =>
  labs.value.filter(
    (lab) =>
      (category.value === '全部' || lab.category === category.value) &&
      (lab.name + lab.code).toLowerCase().includes(search.value.trim().toLowerCase()) &&
      (building.value === '全部楼栋' || lab.location.startsWith(building.value)) &&
      (availability.value !== '仅看可预约' || lab.freeSlots > 0) &&
      lab.matchesTime &&
      lab.capacity >= Number(route.query.people || 1),
  ),
)
watch([category, search, building, availability], () => {
  page.value = 1
})

onMounted(async () => {
  try {
    const response = await axios.get('/labs', {
      params: { date: route.query.date, time: route.query.time },
    })
    labs.value = response.data
  } catch {
    // 请求错误由 Axios 统一提示。
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <main class="page">
    <div class="section-heading page-heading">
      <h1>实验室</h1>
      <a-input
        v-model:value="search"
        allow-clear
        placeholder="搜索实验室名称或编号"
        style="width: 314px"
        size="large"
      />
    </div>
    <a-tabs v-model:active-key="category" class="paper-tabs">
      <a-tab-pane v-for="item in ['全部', ...categories]" :key="item" :tab="item" />
    </a-tabs>
    <div class="section-heading filters">
      <span class="muted">{{ filtered.length }} 间实验室</span>
      <a-space>
        <a-select v-model:value="building" :options="buildings.map((value) => ({ value }))" />
        <a-select
          v-model:value="availability"
          :options="[{ value: '所有状态', label: '可预约' }, { value: '仅看可预约' }]"
        />
      </a-space>
    </div>
    <a-spin :spinning="loading">
      <div v-if="filtered.length" class="lab-grid">
        <a-card v-for="lab in filtered.slice((page - 1) * 6, page * 6)" :key="lab.id">
          <div class="lab-card-content">
            <div>
              <div class="lab-card-title">
                <span class="lab-symbol"
                  ><DesktopOutlined v-if="lab.category === '计算机'" /><ExperimentOutlined v-else
                /></span>
                <div>
                  <h3>{{ lab.name }}</h3>
                  <p class="muted">{{ lab.location }}</p>
                </div>
              </div>
              <div class="lab-card-status">
                <span class="muted">{{ lab.capacity }} 人</span>
                <StatusTag
                  :status="
                    lab.status === '开放中'
                      ? lab.freeSlots
                        ? '有空闲'
                        : route.query.date
                          ? '所选日期无空闲'
                          : '今日无空闲'
                      : lab.status
                  "
                />
              </div>
            </div>
            <a-image
              class="lab-card-photo"
              :src="lab.hasPhoto ? uploadedLabPhoto(lab.id) : sampleLabPhoto(lab)"
              :preview="false"
              loading="lazy"
              alt=""
            />
          </div>
          <RouterLink class="lab-card-action" :to="{ path: '/labs/' + lab.id, query: route.query }"
            >查看详情 →</RouterLink
          >
        </a-card>
      </div>
      <a-empty v-else-if="!loading" description="没有符合条件的实验室" />
    </a-spin>
    <ListPager v-model:current="page" :total="filtered.length" :size="6" />
  </main>
</template>
