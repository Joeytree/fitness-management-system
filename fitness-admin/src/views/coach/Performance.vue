<template>
  <div class="page-card">
    <div class="toolbar">
      <el-radio-group v-model="days" size="small" @change="load">
        <el-radio-button :value="7">近 7 天</el-radio-button>
        <el-radio-button :value="30">近 30 天</el-radio-button>
        <el-radio-button :value="90">近 90 天</el-radio-button>
      </el-radio-group>
      <div class="spacer"></div>
      <span class="muted">指标口径固定，不随筛选变化；带教 &lt; 5 人标注「样本不足」</span>
      <el-button style="margin-left:12px" :loading="loading" @click="load">刷新</el-button>
    </div>

    <el-table :data="rows" stripe v-loading="loading" size="small">
      <el-table-column label="教练" min-width="160" fixed>
        <template #default="{ row }">
          <div style="font-weight:600">{{ row.coachName || row.username }}</div>
          <div class="muted">
            {{ row.username }}
            <el-tag v-if="row.auditStatus !== 1" size="small" type="warning" effect="plain" style="margin-left:4px">未审核</el-tag>
            <el-tag v-else-if="row.acceptStatus === 0" size="small" type="info" effect="plain" style="margin-left:4px">已暂停</el-tag>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="带教" width="90" sortable :sort-method="(a,b)=>a.studentCount-b.studentCount">
        <template #default="{ row }">
          {{ row.studentCount }}<span class="muted"> / {{ row.maxStudents }}</span>
        </template>
      </el-table-column>
      <el-table-column label="活跃" width="110" sortable :sort-method="(a,b)=>a.activeCount-b.activeCount">
        <template #default="{ row }">
          {{ row.activeCount }}
          <span class="muted">（{{ row.activeRate == null ? '—' : row.activeRate + '%' }}）</span>
        </template>
      </el-table-column>
      <el-table-column prop="trainCount" label="训练人次" width="100" sortable />
      <el-table-column label="平均响应" width="110" sortable :sort-method="(a,b)=>(a.avgReplyHours||999)-(b.avgReplyHours||999)">
        <template #default="{ row }">{{ row.avgReplyHours == null ? '—' : row.avgReplyHours + ' h' }}</template>
      </el-table-column>
      <el-table-column prop="pendingReply" label="待回复" width="90" sortable />
      <el-table-column label="满意度" width="120" sortable :sort-method="(a,b)=>(a.avgRating||0)-(b.avgRating||0)">
        <template #default="{ row }">
          <template v-if="row.avgRating != null">
            <span style="color:#f59e0b">★</span> {{ row.avgRating }}
            <span class="muted">（{{ row.ratingCount }} 条）</span>
          </template>
          <span v-else class="muted">—</span>
        </template>
      </el-table-column>
      <el-table-column label="履约率" width="110" sortable :sort-method="(a,b)=>(a.fulfillRate||-1)-(b.fulfillRate||-1)">
        <template #default="{ row }">
          <span v-if="row.fulfillRate != null">{{ row.fulfillRate }}%</span>
          <span v-else class="muted">—</span>
        </template>
      </el-table-column>
      <el-table-column prop="riskCount" label="风险" width="80" sortable />
      <el-table-column label="样本" width="100">
        <template #default="{ row }">
          <el-tag v-if="!row.sampleEnough" size="small" type="info" effect="plain">样本不足</el-tag>
          <span v-else class="muted">正常</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openDetail(row)">明细</el-button>
          <el-button link type="warning" size="small" @click="toggleAccept(row)">
            {{ row.acceptStatus === 0 ? '恢复接单' : '暂停接单' }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <div v-if="!rows.length && !loading" class="empty-tip">暂无教练数据</div>

    <el-drawer v-model="drawer" :title="'绩效明细 · ' + (detail.coachName || '')" size="560px">
      <div v-if="detail.coachId">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="带教">{{ detail.studentCount }} 人</el-descriptions-item>
          <el-descriptions-item label="周期">{{ detail.days }} 天</el-descriptions-item>
          <el-descriptions-item label="活跃">{{ detail.activeCount }} 人（{{ detail.activeRate == null ? '—' : detail.activeRate + '%' }}）</el-descriptions-item>
          <el-descriptions-item label="训练人次">{{ detail.trainCount }}</el-descriptions-item>
          <el-descriptions-item label="平均响应">{{ detail.avgReplyHours == null ? '—' : detail.avgReplyHours + ' 小时' }}</el-descriptions-item>
          <el-descriptions-item label="待回复">{{ detail.pendingReply }}</el-descriptions-item>
          <el-descriptions-item label="满意度">
            {{ detail.avgRating == null ? '—' : detail.avgRating + '（' + detail.ratingCount + ' 条）' }}
          </el-descriptions-item>
          <el-descriptions-item label="履约率">
            {{ detail.fulfillRate == null ? '—' : detail.fulfillRate + '%（完成 ' + detail.bookingDone + ' / 爽约 ' + detail.bookingNoShow + '）' }}
          </el-descriptions-item>
        </el-descriptions>

        <div class="sub-title">训练量趋势</div>
        <div ref="trendRef" style="height:240px"></div>
        <div v-if="!detail.trend || !detail.trend.length" class="empty-tip" style="height:240px;line-height:240px">
          该周期内暂无训练记录
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { nextTick, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import * as echarts from 'echarts'
import request from '../../api/request'

const loading = ref(false)
const rows = ref([])
const days = ref(30)
const drawer = ref(false)
const detail = ref({})
const trendRef = ref(null)
let chart = null

const load = async () => {
  loading.value = true
  try {
    rows.value = await request.get('/admin/coach/perf', { params: { days: days.value } })
  } finally {
    loading.value = false
  }
}

onMounted(load)

const openDetail = async row => {
  detail.value = await request.get(`/admin/coach/perf/${row.coachId}`, { params: { days: days.value } })
  drawer.value = true
  await nextTick()
  renderTrend()
}

const renderTrend = () => {
  if (!trendRef.value) return
  if (chart) { chart.dispose(); chart = null }
  const trend = detail.value.trend || []
  if (!trend.length) return
  chart = echarts.init(trendRef.value)
  chart.setOption({
    grid: { left: 40, right: 16, top: 20, bottom: 30 },
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', data: trend.map(t => t.d), axisLabel: { fontSize: 11 } },
    yAxis: { type: 'value', minInterval: 1 },
    series: [{
      type: 'bar', data: trend.map(t => t.c), barMaxWidth: 22,
      itemStyle: { color: '#10b981', borderRadius: [4, 4, 0, 0] }
    }]
  })
}

const toggleAccept = async row => {
  const to = row.acceptStatus === 0 ? 1 : 0
  await ElMessageBox.confirm(
    to === 0 ? `暂停「${row.coachName}」接单？暂停后不再出现在教练市场` : `恢复「${row.coachName}」接单？`,
    '确认操作', { type: 'warning' }
  )
  await request.put(`/admin/coach/profile/${row.coachId}`, { acceptStatus: to })
  ElMessage.success('已更新')
  await load()
}
</script>

<style scoped>
.toolbar { display: flex; align-items: center; margin-bottom: 14px; }
.spacer { flex: 1; }
.muted { color: #94a3b8; font-size: 12px; }
.sub-title { font-size: 14px; font-weight: 700; margin: 20px 0 8px; }
.empty-tip { padding: 26px; text-align: center; color: #94a3b8; background: #f8fafc; border-radius: 10px; font-size: 13px; margin-top: 12px; }
</style>
