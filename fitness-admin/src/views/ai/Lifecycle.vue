<template>
  <div class="page-card">
    <div class="toolbar">
      <el-button-group>
        <el-button :type="days === 7 ? 'primary' : ''" @click="setDays(7)">近 7 天</el-button>
        <el-button :type="days === 30 ? 'primary' : ''" @click="setDays(30)">近 30 天</el-button>
        <el-button :type="days === 90 ? 'primary' : ''" @click="setDays(90)">近 90 天</el-button>
      </el-button-group>
      <div class="spacer"></div>
      <span class="muted" style="margin-right:10px">已选 {{ selection.length }} 条</span>
      <el-button :disabled="!selection.length" type="primary" @click="batchPostpone">批量延期</el-button>
    </div>

    <div class="stat-row">
      <div class="stat-card danger">
        <div class="sc-label">已过期</div>
        <div class="sc-value">{{ stats.overdue }}</div>
        <div class="sc-sub">超过评审日期仍处于发布态</div>
      </div>
      <div class="stat-card warn">
        <div class="sc-label">临期（{{ days }} 天内）</div>
        <div class="sc-value">{{ stats.dueSoon }}</div>
        <div class="sc-sub">建议在本周内完成复审</div>
      </div>
      <div class="stat-card">
        <div class="sc-label">未设到期日</div>
        <div class="sc-value">{{ stats.noDue }}</div>
        <div class="sc-sub">共 {{ stats.published }} 条已发布</div>
      </div>
    </div>

    <el-table :data="rows" stripe v-loading="loading" @selection-change="s => selection = s" style="margin-top:14px">
      <el-table-column type="selection" width="48" />
      <el-table-column prop="question" label="问题" min-width="280" show-overflow-tooltip />
      <el-table-column prop="category" label="分类" width="120" />
      <el-table-column label="评审到期" width="150">
        <template #default="{ row }">
          <span :class="{ overdue: isOverdue(row.reviewDue) }">{{ row.reviewDue }}</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <el-tag :type="isOverdue(row.reviewDue) ? 'danger' : 'warning'" size="small" effect="light">
            {{ isOverdue(row.reviewDue) ? '已过期' : '临期' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="version" label="版本" width="80" />
      <el-table-column label="操作" width="220" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="postponeOne(row, 90)">延期 90 天</el-button>
          <el-button link type="primary" size="small" @click="editDue(row)">改日期</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination background layout="total, prev, pager, next" :total="total" :page-size="10" :current-page="page"
                   @current-change="p => { page = p; load() }" style="margin-top:14px;justify-content:flex-end" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../../api/request'

const rows = ref([])
const total = ref(0)
const page = ref(1)
const days = ref(7)
const stats = ref({ overdue: 0, dueSoon: 0, noDue: 0, published: 0 })
const selection = ref([])
const loading = ref(false)

function isOverdue(d) {
  if (!d) return false
  return new Date(d) < new Date(new Date().toDateString())
}

async function load() {
  loading.value = true
  try {
    stats.value = await request.get('/admin/ai/knowledge/lifecycle', { params: { days: days.value } })
    const d = await request.get('/admin/ai/knowledge/expiring', { params: { days: days.value, page: page.value, pageSize: 10 } })
    rows.value = d.list || []
    total.value = d.total || 0
  } finally { loading.value = false }
}

function setDays(v) { days.value = v; page.value = 1; load() }

async function postponeOne(row, step) {
  await request.put('/admin/ai/knowledge/qa/batch-due', { ids: [row.id], days: step })
  ElMessage.success(`已延期 ${step} 天`)
  load()
}

async function editDue(row) {
  const { value } = await ElMessageBox.prompt('输入新的评审到期日（YYYY-MM-DD）', '设置到期日', {
    inputValue: row.reviewDue || '', inputPattern: /^\d{4}-\d{2}-\d{2}$/, inputErrorMessage: '格式：2027-01-01'
  })
  await request.put(`/admin/ai/knowledge/qa/${row.id}/due`, null, { params: { date: value } })
  ElMessage.success('已更新')
  load()
}

async function batchPostpone() {
  const ids = selection.value.map(r => r.id)
  const { value } = await ElMessageBox.prompt(`批量延期 ${ids.length} 条，输入天数`, '批量延期', { inputValue: '90' })
  await request.put('/admin/ai/knowledge/qa/batch-due', { ids, days: Number(value) || 90 })
  ElMessage.success('已批量延期')
  load()
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; align-items: center; margin-bottom: 14px; }
.spacer { flex: 1; }
.stat-row { display: grid; grid-template-columns: repeat(3, 1fr); gap: 14px; }
.stat-card { background: #fff; border-radius: 12px; padding: 16px 18px; border: 1px solid #eef2f6; }
.stat-card.warn { background: #fffaf2; }
.stat-card.danger { background: #fff6f6; }
.sc-label { font-size: 12px; color: #8b968f; }
.sc-value { font-size: 28px; font-weight: 800; margin-top: 4px; color: #1f2d3d; }
.sc-sub { font-size: 11px; color: #9aa4ae; margin-top: 4px; }
.overdue { color: #e05252; font-weight: 600; }
</style>
