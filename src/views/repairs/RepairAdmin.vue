<script setup>
import { computed, onMounted, ref } from 'vue'
import { message } from 'ant-design-vue'
import axios from '../../api.js'
import { timeLabel } from '../../display.js'

const tickets = ref([])
const loading = ref(true)
const busy = ref(false)
const selected = ref(null)
const filter = ref('全部')
const category = ref('全部类别')
const search = ref('')
const form = ref({ status: '', note: '', result: '' })
const visible = computed(() =>
  tickets.value.filter(
    (item) =>
      (filter.value === '全部' || item.status === filter.value) &&
      (category.value === '全部类别' || item.faultCategory === category.value) &&
      (item.title + item.reporterName + (item.equipmentName || ''))
        .toLowerCase()
        .includes(search.value.trim().toLowerCase()),
  ),
)
const columns = [
  { title: '报修内容', dataIndex: 'title' },
  { title: '故障类别', dataIndex: 'faultCategory', width: 110 },
  { title: '报修人', dataIndex: 'reporterName', width: 105 },
  { title: '实验室 / 设备', key: 'location', width: 220 },
  { title: '提交时间', key: 'createdAt', width: 155 },
  { title: '状态', dataIndex: 'status', width: 100 },
  { title: '操作', key: 'action', width: 80 },
]

onMounted(async () => {
  try {
    tickets.value = (await axios.get('/admin/repairs')).data
  } catch {
    /* 请求错误由 Axios 统一提示。 */
  } finally {
    loading.value = false
  }
})

async function showDetail(item) {
  try {
    selected.value = (await axios.get('/admin/repairs/' + item.id)).data
    form.value = {
      status: selected.value.status === '待处理' ? '处理中' : selected.value.status,
      note: '',
      result: '',
    }
  } catch {
    /* 请求错误由 Axios 统一提示。 */
  }
}

async function save() {
  if (busy.value) return
  if (!form.value.note.trim()) return message.warning('请填写处理记录')
  if (['已完成', '已驳回'].includes(form.value.status) && !form.value.result.trim())
    return message.warning('请填写处理结果')
  busy.value = true
  try {
    selected.value = (
      await axios.post('/admin/repairs/' + selected.value.id, {
        status: form.value.status,
        note: form.value.note.trim(),
        result: form.value.result.trim(),
      })
    ).data
    tickets.value = (await axios.get('/admin/repairs')).data
    form.value = { status: selected.value.status, note: '', result: '' }
    message.success('处理记录已保存')
  } catch {
    /* 请求错误由 Axios 统一提示。 */
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <main>
    <div class="section-heading page-heading"><h1>报修处理</h1></div>
    <div class="filters">
      <a-input v-model:value="search" allow-clear placeholder="搜索标题、报修人或设备" /><a-select
        v-model:value="category"
        :options="
          ['全部类别', '设备故障', '设施故障', '环境问题', '其他'].map((value) => ({ value }))
        "
      /><a-select
        v-model:value="filter"
        :options="
          ['全部', '待处理', '处理中', '已完成', '已驳回', '已撤回'].map((value) => ({ value }))
        "
      />
    </div>
    <a-table
      class="paper-table"
      :columns="columns"
      :data-source="visible"
      row-key="id"
      :loading="loading"
      :scroll="{ x: 800 }"
      :pagination="{ pageSize: 8 }"
    >
      <template #bodyCell="{ column, record }">
        <template v-if="column.key === 'location'"
          >{{ record.labName || '未指定实验室'
          }}{{ record.equipmentName ? ' · ' + record.equipmentName : '' }}</template
        >
        <template v-else-if="column.key === 'createdAt'">{{
          timeLabel(record.createdAt)
        }}</template>
        <a-tag
          v-else-if="column.dataIndex === 'status'"
          :color="
            record.status === '已完成'
              ? 'green'
              : record.status === '已驳回'
                ? 'red'
                : record.status === '已撤回'
                  ? 'default'
                  : record.status === '处理中'
                    ? 'blue'
                    : 'gold'
          "
          >{{ record.status }}</a-tag
        >
        <a-button v-else-if="column.key === 'action'" type="link" @click="showDetail(record)"
          >处理</a-button
        >
      </template>
    </a-table>
    <a-drawer
      :open="!!selected"
      title="报修处理"
      width="min(500px, 100vw)"
      root-class-name="paper-drawer"
      :closable="!busy"
      :mask-closable="!busy"
      @close="!busy && (selected = null)"
    >
      <template v-if="selected">
        <h2>{{ selected.title }}</h2>
        <dl class="info-grid">
          <dt>报修人</dt>
          <dd>{{ selected.reporterName }}</dd>
          <dt>故障类别</dt>
          <dd>{{ selected.faultCategory }}</dd>
          <dt>实验室</dt>
          <dd>{{ selected.labName || '未指定' }}</dd>
          <dt>设备</dt>
          <dd>{{ selected.equipmentName || '未指定' }}</dd>
          <dt>提交时间</dt>
          <dd>{{ timeLabel(selected.createdAt) }}</dd>
          <dt>故障描述</dt>
          <dd>{{ selected.description }}</dd>
          <template v-if="selected.result"
            ><dt>处理结果</dt>
            <dd>{{ selected.result }}</dd></template
          >
        </dl>
        <h3 class="repair-history-heading">处理历史</h3>
        <a-timeline
          ><a-timeline-item v-for="event in selected.events" :key="event.id"
            ><strong>{{ event.toStatus }}</strong> · {{ event.actorName }} ·
            {{ timeLabel(event.createdAt) }}
            <p>{{ event.note }}</p></a-timeline-item
          ></a-timeline
        >
        <a-form
          v-if="!['已完成', '已驳回', '已撤回'].includes(selected.status)"
          id="repair-process-form"
          :model="form"
          layout="vertical"
          @finish="save"
        >
          <a-form-item label="处理状态"
            ><a-select
              v-model:value="form.status"
              :options="['处理中', '已完成', '已驳回'].map((value) => ({ value }))"
          /></a-form-item>
          <a-form-item label="处理记录"
            ><a-textarea
              v-model:value="form.note"
              maxlength="1000"
              :rows="3"
              placeholder="填写本次处理过程"
          /></a-form-item>
          <a-form-item v-if="['已完成', '已驳回'].includes(form.status)" label="处理结果"
            ><a-textarea
              v-model:value="form.result"
              maxlength="1000"
              :rows="3"
              placeholder="填写最终结果，报修人可查看"
          /></a-form-item>
        </a-form>
      </template>
      <template v-if="selected && !['已完成', '已驳回', '已撤回'].includes(selected.status)" #footer
        ><a-button type="primary" html-type="submit" form="repair-process-form" :loading="busy"
          >保存处理</a-button
        ></template
      >
    </a-drawer>
  </main>
</template>
