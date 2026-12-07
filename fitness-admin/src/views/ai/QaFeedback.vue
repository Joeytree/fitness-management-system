<template>
  <div class="page-card">
    <div class="toolbar">
      <el-select v-model="status" placeholder="全部状态" clearable style="width:140px" @change="load">
        <el-option label="待处理" :value="0" />
        <el-option label="已采纳" :value="1" />
        <el-option label="已忽略" :value="2" />
      </el-select>
      <div class="spacer"></div>
      <el-button @click="load">刷新</el-button>
    </div>

    <el-table :data="rows" stripe v-loading="loading">
      <el-table-column prop="logId" label="问答ID" width="90" />
      <el-table-column label="类型" width="100">
        <template #default="{ row }">
          <el-tag :type="row.type === 1 ? 'success' : (row.type === 2 ? 'warning' : 'danger')" size="small" effect="light">
            {{ { 1: '有用', 2: '无用', 3: '纠错' }[row.type] }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="reasonCode" label="原因" width="130" />
      <el-table-column prop="content" label="用户补充/纠错内容" min-width="260" show-overflow-tooltip />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <span :class="['st', 'st-' + row.status]">{{ { 0: '待处理', 1: '已采纳', 2: '已忽略' }[row.status] }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="handleNote" label="处理说明" min-width="180" show-overflow-tooltip />
      <el-table-column prop="createTime" label="时间" width="170" />
      <el-table-column label="操作" width="170" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" :disabled="row.status !== 0" @click="handle(row, 1)">采纳成草稿</el-button>
          <el-button link type="danger" size="small" :disabled="row.status !== 0" @click="handle(row, 2)">忽略</el-button>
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
const status = ref(null)
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    const params = { page: page.value, pageSize: 10 }
    if (status.value !== null && status.value !== '') params.status = status.value
    const d = await request.get('/admin/ai/qa/feedback', { params })
    rows.value = d.list || []
    total.value = d.total || 0
  } finally { loading.value = false }
}

async function handle(row, s) {
  const label = s === 1 ? '采纳并生成知识草稿' : '忽略该反馈'
  await ElMessageBox.confirm(`确定${label}？`, '确认', { type: 'warning' })
  const r = await request.put(`/admin/ai/qa/feedback/${row.id}/handle`, null, { params: { status: s } })
  ElMessage.success(s === 1 ? `已生成知识草稿 #${r.qaId}` : '已忽略')
  load()
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; align-items: center; margin-bottom: 14px; }
.spacer { flex: 1; }
.st { font-size: 12px; padding: 2px 8px; border-radius: 4px; }
.st-0 { background: #fdf3e6; color: #c07a2c; }
.st-1 { background: #e8f7ef; color: #0e8f64; }
.st-2 { background: #f1f3f5; color: #7b8794; }
</style>
