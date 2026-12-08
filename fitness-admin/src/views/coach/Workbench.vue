<template>
  <div class="page-card">
    <div class="toolbar">
      <div class="title-block">
        <div class="page-title">教练工作台</div>
        <div class="muted">今天该做什么，一屏看完</div>
      </div>
      <div class="spacer"></div>
      <span class="muted" v-if="updatedAt">数据更新于 {{ updatedAt }}</span>
      <el-button style="margin-left:12px" :loading="loading" @click="loadAll">刷新</el-button>
    </div>

    <div class="metric-grid" v-loading="loading">
      <div class="metric">
        <div class="metric-label">带教学员</div>
        <div class="metric-value">{{ d.studentCount || 0 }}</div>
        <div class="metric-sub">上限 {{ d.maxStudents || 50 }}</div>
      </div>
      <div class="metric">
        <div class="metric-label">本周活跃</div>
        <div class="metric-value">{{ d.activeCount || 0 }}</div>
        <div class="metric-sub">活跃率 {{ d.activeRate == null ? '—' : d.activeRate + '%' }}</div>
      </div>
      <div class="metric">
        <div class="metric-label">未回复反馈</div>
        <div class="metric-value" :class="{ warn: d.pendingReply > 0 }">{{ d.pendingReply || 0 }}</div>
        <div class="metric-sub">7 天内提交</div>
      </div>
      <div class="metric">
        <div class="metric-label">今日课程</div>
        <div class="metric-value">{{ d.todayBooking || 0 }}</div>
        <div class="metric-sub">待确认预约 {{ d.pendingBooking || 0 }}</div>
      </div>
      <div class="metric">
        <div class="metric-label">风险学员</div>
        <div class="metric-value" :class="{ danger: d.riskCount > 0 }">{{ d.riskCount || 0 }}</div>
        <div class="metric-sub">7 天以上未训练</div>
      </div>
    </div>

    <div class="section-title">今日待办</div>
    <div class="todo-grid">
      <div class="todo" @click="$router.push('/coach/student')">
        <div class="todo-num">{{ d.pendingApply || 0 }}</div>
        <div class="todo-label">待处理申请</div>
      </div>
      <div class="todo" @click="$router.push('/coach/chat')">
        <div class="todo-num">{{ d.pendingReplyAll || 0 }}</div>
        <div class="todo-label">未回复反馈</div>
      </div>
      <div class="todo" @click="$router.push('/coach/chat')">
        <div class="todo-num">{{ d.pendingPosture || 0 }}</div>
        <div class="todo-label">待点评体态</div>
      </div>
      <div class="todo" @click="$router.push('/coach/schedule')">
        <div class="todo-num">{{ d.pendingBooking || 0 }}</div>
        <div class="todo-label">待确认预约</div>
      </div>
    </div>

    <div class="section-title">
      风险学员
      <span class="muted" style="font-weight:400;font-size:12px;margin-left:8px">7~13 天关注 · 14~29 天预警 · 30 天以上流失</span>
    </div>

    <div v-if="!risk.length" class="empty-tip">暂无风险学员，名下有学员且 7 天未训练时会出现在这里</div>
    <template v-else>
      <div class="toolbar" style="margin-bottom:8px">
        <el-select v-model="remindTemplate" size="small" style="width:150px">
          <el-option label="关心问候" value="care" />
          <el-option label="计划提醒" value="plan" />
          <el-option label="约课邀约" value="invite" />
        </el-select>
        <el-input v-model="remindContent" size="small" placeholder="自定义文案（留空用模板，≤100字）"
                  maxlength="100" show-word-limit style="width:320px;margin-left:8px" />
        <el-button type="primary" size="small" style="margin-left:8px"
                   :disabled="!selected.length" :loading="reminding" @click="doRemind">
          催练所选（{{ selected.length }}）
        </el-button>
        <span class="muted" style="margin-left:10px">同一学员 24 小时内仅提醒 1 次</span>
      </div>

      <el-table :data="risk" stripe size="small" @selection-change="v => selected = v">
        <el-table-column type="selection" width="42" />
        <el-table-column label="学员" min-width="150">
          <template #default="{ row }">
            <div style="font-weight:600">{{ row.nickname || '学员' + row.studentId }}</div>
            <div class="muted">{{ row.phone || '—' }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="groupName" label="分组" width="110">
          <template #default="{ row }">{{ row.groupName || '未分组' }}</template>
        </el-table-column>
        <el-table-column label="最近训练" min-width="150">
          <template #default="{ row }">{{ fmt(row.lastTrain) }}</template>
        </el-table-column>
        <el-table-column label="未训练" width="110" sortable :sort-method="(a,b) => a.daysNoTrain - b.daysNoTrain">
          <template #default="{ row }">{{ row.daysNoTrain }} 天</template>
        </el-table-column>
        <el-table-column label="风险" width="90">
          <template #default="{ row }">
            <el-tag :type="levelType(row.riskLevel)" size="small" effect="light">{{ row.riskLevel }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="110">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="remindOne(row)">单独提醒</el-button>
          </template>
        </el-table-column>
      </el-table>
    </template>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../../api/request'

const loading = ref(false)
const reminding = ref(false)
const d = ref({})
const risk = ref([])
const selected = ref([])
const remindTemplate = ref('care')
const remindContent = ref('')
const updatedAt = ref('')

const loadAll = async () => {
  loading.value = true
  try {
    const [dash, risks] = await Promise.all([
      request.get('/coach/dashboard'),
      request.get('/coach/student/risk')
    ])
    d.value = dash || {}
    risk.value = risks || []
    updatedAt.value = new Date().toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
  } finally {
    loading.value = false
  }
}

onMounted(loadAll)

const fmt = v => (v ? String(v).replace('T', ' ').slice(0, 16) : '无训练记录')
const levelType = l => (l === '流失' ? 'danger' : l === '预警' ? 'warning' : 'info')

const send = async ids => {
  reminding.value = true
  try {
    const res = await request.post('/coach/student/remind', {
      studentIds: ids,
      template: remindTemplate.value,
      content: remindContent.value || null
    })
    ElMessage.success(`已发送 ${res.sent} 条${res.skipped ? `，${res.skipped} 人 24 小时内已提醒过` : ''}`)
    remindContent.value = ''
    await loadAll()
  } finally {
    reminding.value = false
  }
}

const doRemind = () => send(selected.value.map(r => r.studentId))
const remindOne = row => send([row.studentId])
</script>

<style scoped>
.toolbar { display: flex; align-items: center; margin-bottom: 14px; }
.spacer { flex: 1; }
.page-title { font-size: 18px; font-weight: 700; }
.title-block { line-height: 1.4; }
.metric-grid { display: grid; grid-template-columns: repeat(5, 1fr); gap: 12px; }
.metric { background: #f8fafc; border: 1px solid #eef2f7; border-radius: 10px; padding: 14px 16px; }
.metric-label { font-size: 13px; color: #64748b; }
.metric-value { font-size: 26px; font-weight: 700; color: #0f172a; margin: 4px 0 2px; }
.metric-value.warn { color: #d97706; }
.metric-value.danger { color: #dc2626; }
.metric-sub { font-size: 12px; color: #94a3b8; }
.section-title { font-size: 15px; font-weight: 700; margin: 20px 0 10px; }
.todo-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; }
.todo { border: 1px solid #eef2f7; border-radius: 10px; padding: 12px 16px; cursor: pointer; transition: all .15s; }
.todo:hover { border-color: #10b981; background: #f0fdf9; }
.todo-num { font-size: 22px; font-weight: 700; color: #0f172a; }
.todo-label { font-size: 13px; color: #64748b; }
.empty-tip { padding: 26px; text-align: center; color: #94a3b8; background: #f8fafc; border-radius: 10px; font-size: 13px; }
.muted { color: #94a3b8; font-size: 12px; }
</style>
