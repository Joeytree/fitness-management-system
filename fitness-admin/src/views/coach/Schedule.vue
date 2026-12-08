<template>
  <div class="page-card">
    <el-tabs v-model="tab">
      <el-tab-pane label="我的排期" name="schedule">
        <div class="toolbar">
          <el-date-picker v-model="range" type="daterange" value-format="YYYY-MM-DD"
                          start-placeholder="开始日期" end-placeholder="结束日期" style="width:260px"
                          @change="loadSchedules" />
          <el-button style="margin-left:10px" @click="loadSchedules">查询</el-button>
          <div class="spacer"></div>
          <el-button type="primary" @click="openCreate">新增时段</el-button>
        </div>

        <el-table :data="schedules" stripe size="small" v-loading="loadingSchedule">
          <el-table-column prop="scheduleDate" label="日期" width="120" />
          <el-table-column label="时间" width="140">
            <template #default="{ row }">{{ hhmm(row.startTime) }} - {{ hhmm(row.endTime) }}</template>
          </el-table-column>
          <el-table-column label="类型" width="90">
            <template #default="{ row }">{{ row.capacity > 1 ? '小班' : '私教' }}</template>
          </el-table-column>
          <el-table-column label="名额" width="100">
            <template #default="{ row }">{{ row.booked || 0 }} / {{ row.capacity }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="row.status === 2 ? 'info' : row.status === 1 ? 'warning' : 'success'" size="small" effect="light">
                {{ ['可约', '已满', '已关闭'][row.status || 0] }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="remark" label="备注" min-width="160">
            <template #default="{ row }">{{ row.remark || '—' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="150" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" v-if="row.status !== 2" @click="setStatus(row, 2)">关闭</el-button>
              <el-button link type="primary" size="small" v-else @click="setStatus(row, 0)">开放</el-button>
              <el-button link type="danger" size="small" @click="remove(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div v-if="!schedules.length && !loadingSchedule" class="empty-tip">
          还没有排期，先新增可约时段，学员才能在教练详情页预约
        </div>
      </el-tab-pane>

      <el-tab-pane label="预约处理" name="booking">
        <div class="toolbar">
          <el-radio-group v-model="bookingStatus" size="small" @change="loadBookings">
            <el-radio-button :value="null">全部</el-radio-button>
            <el-radio-button :value="0">待确认</el-radio-button>
            <el-radio-button :value="1">已确认</el-radio-button>
            <el-radio-button :value="3">已完成</el-radio-button>
            <el-radio-button :value="2">已取消</el-radio-button>
            <el-radio-button :value="4">爽约</el-radio-button>
          </el-radio-group>
          <div class="spacer"></div>
          <el-button @click="loadBookings" :loading="loadingBooking">刷新</el-button>
        </div>

        <el-table :data="bookings" stripe size="small" v-loading="loadingBooking">
          <el-table-column label="学员" min-width="150">
            <template #default="{ row }">
              <div style="font-weight:600">{{ row.nickname || '学员' + row.userId }}</div>
              <div class="muted">{{ row.phone || '—' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="课程时间" min-width="180">
            <template #default="{ row }">{{ row.scheduleDate }} {{ hhmm(row.startTime) }}-{{ hhmm(row.endTime) }}</template>
          </el-table-column>
          <el-table-column label="学员留言" min-width="140">
            <template #default="{ row }">{{ row.userNote || '—' }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="bookingTag(row.status)" size="small" effect="light">{{ bookingText(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="评分" width="90">
            <template #default="{ row }">{{ row.rating ? row.rating + ' 星' : '—' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="200" fixed="right">
            <template #default="{ row }">
              <template v-if="row.status === 0">
                <el-button link type="primary" size="small" @click="act(row, 'confirm', '确认该预约？')">确认</el-button>
                <el-button link type="danger" size="small" @click="cancelBooking(row)">拒绝</el-button>
              </template>
              <template v-else-if="row.status === 1">
                <el-button link type="primary" size="small" @click="act(row, 'complete', '标记本次课程已完成？')">完成</el-button>
                <el-button link type="warning" size="small" @click="act(row, 'noshow', '标记学员爽约？')">爽约</el-button>
                <el-button link type="danger" size="small" @click="cancelBooking(row)">取消</el-button>
              </template>
              <span v-else class="muted">—</span>
            </template>
          </el-table-column>
        </el-table>
        <div v-if="!bookings.length && !loadingBooking" class="empty-tip">暂无预约记录</div>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="dialog" title="新增可约时段" width="460px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="日期">
          <el-date-picker v-model="form.date" type="date" value-format="YYYY-MM-DD" style="width:100%" />
        </el-form-item>
        <el-form-item label="开始">
          <el-time-select v-model="form.start" start="06:00" end="23:00" step="00:30" style="width:100%" />
        </el-form-item>
        <el-form-item label="结束">
          <el-time-select v-model="form.end" start="06:30" end="23:30" step="00:30" style="width:100%" />
        </el-form-item>
        <el-form-item label="容量">
          <el-input-number v-model="form.capacity" :min="1" :max="20" />
          <span class="muted" style="margin-left:8px">1 = 私教，&gt;1 = 小班</span>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" maxlength="60" placeholder="如：增肌课 / 带器械" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveSchedule">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../../api/request'

const tab = ref('schedule')
const loadingSchedule = ref(false)
const loadingBooking = ref(false)
const saving = ref(false)
const schedules = ref([])
const bookings = ref([])
const bookingStatus = ref(null)
const dialog = ref(false)
const range = ref([todayStr(), dateAfter(14)])
const form = ref({})

function todayStr() {
  return new Date().toISOString().slice(0, 10)
}
function dateAfter(n) {
  const d = new Date()
  d.setDate(d.getDate() + n)
  return d.toISOString().slice(0, 10)
}
const hhmm = t => (t ? String(t).slice(0, 5) : '')
const bookingText = s => ['待确认', '已确认', '已取消', '已完成', '爽约'][s] || '—'
const bookingTag = s => ['warning', 'primary', 'info', 'success', 'danger'][s] || 'info'

const loadSchedules = async () => {
  loadingSchedule.value = true
  try {
    schedules.value = await request.get('/coach/schedule', {
      params: { from: range.value?.[0], to: range.value?.[1] }
    })
  } finally {
    loadingSchedule.value = false
  }
}

const loadBookings = async () => {
  loadingBooking.value = true
  try {
    bookings.value = await request.get('/coach/booking', { params: { status: bookingStatus.value } })
  } finally {
    loadingBooking.value = false
  }
}

onMounted(() => { loadSchedules(); loadBookings() })

const openCreate = () => {
  form.value = { date: range.value?.[0] || todayStr(), start: '19:00', end: '20:00', capacity: 1, remark: '' }
  dialog.value = true
}

const saveSchedule = async () => {
  saving.value = true
  try {
    await request.post('/coach/schedule', form.value)
    ElMessage.success('时段已创建')
    dialog.value = false
    await loadSchedules()
  } finally {
    saving.value = false
  }
}

const setStatus = async (row, status) => {
  await request.put(`/coach/schedule/${row.id}`, { status })
  ElMessage.success(status === 2 ? '已关闭该时段' : '已重新开放')
  await loadSchedules()
}

const remove = async row => {
  await ElMessageBox.confirm(`删除 ${row.scheduleDate} ${hhmm(row.startTime)} 的时段？`, '确认删除', { type: 'warning' })
  await request.delete(`/coach/schedule/${row.id}`)
  ElMessage.success('已删除')
  await loadSchedules()
}

const act = async (row, action, tip) => {
  await ElMessageBox.confirm(tip, '确认操作', { type: 'warning' })
  await request.put(`/coach/booking/${row.bookingId}/${action}`)
  ElMessage.success('操作成功')
  await Promise.all([loadBookings(), loadSchedules()])
}

const cancelBooking = async row => {
  const { value } = await ElMessageBox.prompt('请填写取消原因（会通知学员）', '取消预约', {
    inputPlaceholder: '如：临时有事，改约周三',
    inputValidator: v => (v && v.trim() ? true : '请填写原因')
  })
  await request.put(`/coach/booking/${row.bookingId}/cancel`, null, { params: { reason: value } })
  ElMessage.success('已取消并通知学员')
  await Promise.all([loadBookings(), loadSchedules()])
}
</script>

<style scoped>
.toolbar { display: flex; align-items: center; margin-bottom: 12px; }
.spacer { flex: 1; }
.muted { color: #94a3b8; font-size: 12px; }
.empty-tip { padding: 26px; text-align: center; color: #94a3b8; background: #f8fafc; border-radius: 10px; font-size: 13px; }
</style>
