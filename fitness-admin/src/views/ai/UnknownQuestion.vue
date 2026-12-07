<template>
  <div class="page-card">
    <div class="toolbar">
      <el-select v-model="status" placeholder="全部状态" clearable style="width:150px" @change="load">
        <el-option label="待处理" :value="0" />
        <el-option label="已生成草稿" :value="1" />
        <el-option label="已转人工" :value="2" />
        <el-option label="已忽略" :value="3" />
      </el-select>
      <div class="spacer"></div>
      <el-button @click="load">刷新</el-button>
    </div>

    <el-table :data="rows" stripe v-loading="loading">
      <el-table-column prop="question" label="用户原问法" min-width="280" />
      <el-table-column prop="askCount" label="被问次数" width="110">
        <template #default="{ row }">
          <el-tag :type="row.askCount >= 3 ? 'danger' : 'info'" size="small" effect="light">{{ row.askCount }} 次</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="120">
        <template #default="{ row }">{{ { 0: '待处理', 1: '已生成草稿', 2: '已转人工', 3: '已忽略' }[row.status] }}</template>
      </el-table-column>
      <el-table-column prop="handleNote" label="处理说明" min-width="180" show-overflow-tooltip />
      <el-table-column prop="lastTime" label="最近提问" width="170" />
      <el-table-column label="操作" width="270" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" :disabled="row.status !== 0" @click="handle(row, 1)">转草稿</el-button>
          <el-button link type="primary" size="small" :disabled="row.status !== 0" @click="handle(row, 2)">转人工</el-button>
          <el-button link type="danger" size="small" :disabled="row.status !== 0" @click="handle(row, 3)">忽略</el-button>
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

const rows = ref([]); const total = ref(0); const page = ref(1)
const status = ref(null); const loading = ref(false)

async function load() {
  loading.value = true
  try {
    const params = { page: page.value, pageSize: 10 }
    if (status.value !== null && status.value !== '') params.status = status.value
    const d = await request.get('/admin/ai/unknown', { params })
    rows.value = d.list || []; total.value = d.total || 0
  } finally { loading.value = false }
}

async function handle(row, type) {
  const text = { 1: '转知识草稿', 2: '转人工工单', 3: '忽略' }[type]
  await ElMessageBox.confirm(`确定${text}？问题：${row.question}`, '确认', { type: 'warning' })
  const r = await request.put(`/admin/ai/unknown/${row.id}/handle`, null, { params: { handleType: type } })
  ElMessage.success(r.createdId ? `${text}成功（#${r.createdId}）` : '已忽略')
  load()
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; align-items: center; margin-bottom: 14px; }
.spacer { flex: 1; }
</style>
