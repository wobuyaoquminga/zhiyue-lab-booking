<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useStore } from 'vuex'
import { SearchOutlined } from '@ant-design/icons-vue'
import { Atom, Cog, Dna, FlaskConical, Monitor } from '@lucide/vue'
import dayjs from 'dayjs'
import axios from '../../api.js'
import StatusTag from '../../components/StatusTag.vue'
import { categories } from '../../display.js'

const router = useRouter()
const store = useStore()
const labIcons = { 计算机: Monitor, 生物: Dna, 化学: FlaskConical, 物理: Atom, 工程: Cog }
const category = ref('计算机')
const date = ref(dayjs().add(1, 'day'))
const time = ref()
const searchLabs = ref([])
const searchTimes = computed(() =>
  [
    ...new Set(
      searchLabs.value
        .filter((lab) => lab.category === category.value && lab.capacity >= people.value)
        .flatMap((lab) => lab.availableSlots || []),
    ),
  ].sort(),
)
const people = ref(4)
const labs = ref([])
const notices = ref([])
const nextBooking = ref(null)
const noticeIndex = ref(0)
const notice = computed(() => notices.value[noticeIndex.value])
const freeCount = computed(() => labs.value.filter((lab) => lab.freeSlots > 0).length)

watch(
  date,
  async (selected) => {
    const requested = selected.format('YYYY-MM-DD')
    try {
      const response = await axios.get('/labs', { params: { date: requested } })
      if (date.value.format('YYYY-MM-DD') !== requested) return
      searchLabs.value = response.data
      if (!searchTimes.value.includes(time.value)) time.value = searchTimes.value[0]
    } catch {
      // Axios displays the server error.
    }
  },
  { immediate: true },
)
watch(category, () => {
  if (!searchTimes.value.includes(time.value)) time.value = searchTimes.value[0]
})
watch(people, () => {
  if (!searchTimes.value.includes(time.value)) time.value = searchTimes.value[0]
})

onMounted(async () => {
  try {
    const [labResponse, noticeResponse, bookingResponse] = await Promise.all([
      axios.get('/labs'),
      axios.get('/notices'),
      axios.get('/bookings'),
    ])
    labs.value = labResponse.data
    notices.value = noticeResponse.data.slice(0, 3)
    nextBooking.value = bookingResponse.data
      .filter(
        (booking) =>
          booking.status === '已通过' &&
          dayjs(booking.date + 'T' + booking.slot.split('–')[0]).isAfter(dayjs()),
      )
      .sort((a, b) => (a.date + a.slot).localeCompare(b.date + b.slot))[0]
  } catch {
    // 请求错误由 Axios 统一提示。
  }
})
</script>

<template>
  <section class="home-hero">
    <p class="muted">下午好，{{ store.state.user.name }}</p>
    <div class="section-heading">
      <h1>今天想用哪间实验室？</h1>
      <span class="muted"
        >今日空闲 <strong class="free-count">{{ freeCount }}</strong> 间</span
      >
    </div>
    <a-card class="home-search">
      <div class="home-search-field">
        <label for="home-type">实验室类型</label>
        <a-select
          id="home-type"
          v-model:value="category"
          :bordered="false"
          :options="categories.map((value) => ({ value, label: value + '实验室' }))"
        />
      </div>
      <div class="home-search-field">
        <label for="home-date">日期</label>
        <a-date-picker
          id="home-date"
          v-model:value="date"
          :bordered="false"
          :allow-clear="false"
          format="M月D日 ddd"
          :disabled-date="
            (value) =>
              value.isBefore(dayjs(), 'day') || value.isAfter(dayjs().add(90, 'day'), 'day')
          "
        />
      </div>
      <div class="home-search-field">
        <label for="home-time">时间段</label>
        <a-select
          id="home-time"
          v-model:value="time"
          :bordered="false"
          :options="searchTimes.map((value) => ({ value }))"
          placeholder="暂无可预约时段"
        />
      </div>
      <div class="home-search-field">
        <label for="home-people">人数</label>
        <a-input-number
          id="home-people"
          v-model:value="people"
          :min="1"
          :bordered="false"
          addon-after="人"
        />
      </div>
      <a-button
        type="primary"
        size="large"
        :disabled="!time"
        @click="
          router.push({
            path: '/labs',
            query: { category, date: date.format('YYYY-MM-DD'), time, people },
          })
        "
      >
        <template #icon><SearchOutlined aria-hidden="true" /></template>查找空闲
      </a-button>
    </a-card>
  </section>
  <main class="page home-main">
    <div class="home-featured">
      <a-card class="notice-banner">
        <span
          >公告<span v-if="notice"> · {{ dayjs(notice.publishedAt).format('M月D日') }}</span></span
        >
        <h2>{{ notice?.summary || notice?.title || '暂无公告' }}</h2>
        <div class="section-heading banner-actions">
          <div class="banner-dots">
            <a-button
              v-for="(item, index) in notices"
              :key="item.id"
              type="text"
              :class="{ selected: index === noticeIndex }"
              :aria-label="item.title"
              @click="noticeIndex = index"
            />
          </div>
          <RouterLink to="/notices">查看全部公告 →</RouterLink>
        </div>
      </a-card>
      <a-card class="next-booking">
        <div class="section-heading">
          <span class="muted">下一次预约</span
          ><StatusTag v-if="nextBooking" :status="nextBooking.status" />
        </div>
        <template v-if="nextBooking">
          <h2>
            <RouterLink :to="'/bookings/' + nextBooking.id">{{ nextBooking.labName }}</RouterLink>
          </h2>
          <span class="muted"
            >{{
              dayjs(nextBooking.date).isSame(dayjs().add(1, 'day'), 'day')
                ? '明天'
                : dayjs(nextBooking.date).format('M 月 D 日')
            }}
            {{ nextBooking.slot }} · {{ nextBooking.location }}</span
          >
        </template>
        <p v-else class="muted">暂无已通过的预约</p>
      </a-card>
    </div>
    <div class="section-heading common-heading">
      <h2>常用实验室</h2>
      <RouterLink to="/labs">全部实验室</RouterLink>
    </div>
    <div class="home-labs">
      <a-card v-for="lab in labs.slice(0, 4)" :key="lab.id" @click="router.push('/labs/' + lab.id)">
        <div class="home-lab-icon" :class="'type-' + lab.category">
          <component
            :is="labIcons[lab.category]"
            :size="27"
            :stroke-width="1.7"
            aria-hidden="true"
          />
        </div>
        <div>
          <RouterLink :to="'/labs/' + lab.id">{{ lab.name }}</RouterLink>
          <p :class="lab.freeSlots ? 'available' : 'unavailable'">
            {{ lab.freeSlots ? '今日 ' + lab.freeSlots + ' 个空闲时段' : '今日已约满' }}
          </p>
        </div>
      </a-card>
    </div>
  </main>
</template>
