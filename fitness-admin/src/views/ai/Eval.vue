<template>
  <div class="page-card">
    <div class="toolbar">
      <div class="muted">评测口径：正例看「是否命中期望条目」，负例看「是否无证据（应拒答）」。纯检索评测，不调大模型，36 条约 1 秒。</div>
      <div class="spacer"></div>
      <el-button type="primary" :loading="running" @click="run">运行评测</el-button>
    </div>

    <div class="stat-row">
      <div class="stat-card"><div class="sc-label">通过率</div><div class="sc-value">{{ latest.passRate ?? '—' }}<span class="unit">%</span></div><div class="sc-sub">{{ latest.passed || 0 }} / {{ latest.total || 0 }}</div></div>
      <div class="stat-card"><div class="sc-label">正例命中率</div><div class="sc-value">{{ latest.hitRate ?? '—' }}<span class="unit">%</span></div><div class="sc-sub">FAQ 原问法能否命中</div></div>
      <div class="stat-card"><div class="sc-label">负例拒答率</div><div class="sc-value">{{ latest.rejectRate ?? '—' }}<span class="unit">%</span></div><div class="sc-sub">超范围问题不误召回</div></div>
      <div class="stat-card"><div class="sc-label">平均检索耗时</div><div class="sc-value">{{ latest.avgMs ?? '—' }}<span class="unit">ms</span></div><div class="sc-sub">单条检索</div></div>
    </div>

    <el-tabs v-model="tab" style="margin-top:16px">
      <el-tab-pane label="本次明细" name="detail">
        <el-table :data="detail" stripe size="small" :row-class-name="({ row }) => row.passed ? '' : 'fail-row'">
          <el-table-column label="结果" width="80">
            <template #default="{ row }">
              <el-tag :type="row.passed ? 'success' : 'danger'" size="small" effect="light">{{ row.passed ? '通过' : '未通过' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="question" label="用例问法" min-width="260" show-overflow-tooltip />
          <el-table-column label="类型" width="110">
            <template #default="{ row }">{{ row.expectAnswer ? '正例' : '负例' }}</template>
          </el-table-column>
          <el-table-column prop="actual" label="实际结果" min-width="260" show-overflow-tooltip />
          <el-table-column label="置信度" width="100">
            <template #default="{ row }">{{ row.confidence ?? 0 }}</template>
          </el-table-column>
        </el-table>
        <el-empty v-if="!detail.length" description="还没有运行结果，点右上角「运行评测」" :image-size="70" />
      </el-tab-pane>

      <el-tab-pane label="评测用例" name="case">
        <el-table :data="cases" stripe size="small">
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="question" label="问法" min-width="300" />
          <el-table-column prop="category" label="分类" width="120" />
          <el-table-column label="期望" width="150">
            <template #default="{ row }">
              <span v-if="row.expectedQaId">命中 FAQ #{{ row.expectedQaId }}</span>
              <span v-else class="muted">应无证据</span>
            </template>
          </el-table-column>
          <el-table-column prop="note" label="备注" width="140" />
        </el-table>
        <el-pagination background layout="total, prev, pager, next" :total="total" :page-size="10" :current-page="page"
                       @current-change="p => { page = p; loadCases() }" style="margin-top:12px;justify-content:flex-end" />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../../api/request'

const tab = ref('detail')
const running = ref(false)
const latest = ref({})
const detail = ref([])
const cases = ref([])
const total = ref(0)
const page = ref(1)

async function loadLatest() {
  latest.value = (await request.get('/admin/ai/eval/latest')) || {}
  try {
    detail.value = latest.value.detail ? JSON.parse(latest.value.detail) : []
  } catch (e) { detail.value = [] }
}

async function loadCases() {
  const d = await request.get('/admin/ai/eval/case', { params: { page: page.value, pageSize: 10 } })
  cases.value = d.list || []; total.value = d.total || 0
}

async function run() {
  running.value = true
  try {
    const r = await request.post('/admin/ai/eval/run')
    latest.value = r
    detail.value = r.detail || []
    ElMessage.success(`评测完成：通过 ${r.passed}/${r.total}（${r.passRate}%）`)
  } finally { running.value = false }
}

onMounted(() => { loadLatest(); loadCases() })
</script>

<style scoped>
.toolbar { display: flex; align-items: center; margin-bottom: 14px; }
.spacer { flex: 1; }
.muted { color: #98a0ad; font-size: 12px; }
.stat-row { display: grid; grid-template-columns: repeat(4, 1fr); gap: 14px; }
.stat-card { background: #fff; border-radius: 12px; padding: 16px 18px; border: 1px solid #eef2f6; }
.sc-label { font-size: 12px; color: #8b968f; }
.sc-value { font-size: 28px; font-weight: 800; margin-top: 4px; color: #1f2d3d; }
.unit { font-size: 14px; font-weight: 500; margin-left: 2px; color: #8b968f; }
.sc-sub { font-size: 11px; color: #9aa4ae; margin-top: 4px; }
:deep(.fail-row) { background: #fff7f7; }
</style>
