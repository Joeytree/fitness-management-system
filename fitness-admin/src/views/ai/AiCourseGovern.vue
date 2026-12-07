<template>
  <div class="page-card">
    <el-alert type="info" :closable="false" show-icon
              title="这里列出 AI/教练生成的私有课程（status=4，仅本人可见）。「转正」后进入公开课程列表；「清理」会逻辑删除课程并移除其动作关联。"
              style="margin-bottom:12px" />

    <div class="toolbar">
      <el-input v-model="query.keyword" placeholder="课程名称" clearable style="width:220px" @keyup.enter="search" />
      <el-input v-model="query.category" placeholder="分类" clearable style="width:140px;margin-left:10px" @keyup.enter="search" />
      <el-button type="primary" style="margin-left:10px" @click="search">查询</el-button>
      <div class="spacer"></div>
      <span class="muted" style="margin-right:12px">已选 {{ selection.length }} 条</span>
      <el-button :disabled="!selection.length" @click="batchAdopt">批量转正</el-button>
      <el-button type="danger" plain :disabled="!selection.length" @click="batchDelete">批量清理</el-button>
    </div>

    <el-table :data="rows" stripe v-loading="loading" @selection-change="s => selection = s">
      <el-table-column type="selection" width="48" />
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="name" label="课程名" min-width="220" show-overflow-tooltip />
      <el-table-column prop="category" label="分类" width="110" />
      <el-table-column prop="part" label="部位" width="90" />
      <el-table-column label="难度" width="90">
        <template #default="{ row }">{{ { 1: '入门', 2: '进阶', 3: '高级' }[row.difficulty] || '—' }}</template>
      </el-table-column>
      <el-table-column label="时长" width="90">
        <template #default="{ row }">{{ row.duration || 0 }} 分钟</template>
      </el-table-column>
      <el-table-column prop="userId" label="所属用户" width="100" />
      <el-table-column prop="createTime" label="生成时间" width="170" />
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="adopt(row)">转正</el-button>
          <el-button link type="danger" size="small" @click="remove(row)">清理</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination background layout="total, prev, pager, next" :total="total" :page-size="query.pageSize"
                   :current-page="query.page" @current-change="p => { query.page = p; load() }"
                   style="margin-top:14px;justify-content:flex-end" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../../api/request'

const rows = ref([])
const total = ref(0)
const loading = ref(false)
const selection = ref([])
const query = ref({ keyword: '', category: '', page: 1, pageSize: 10 })

async function load() {
  loading.value = true
  try {
    const params = { page: query.value.page, pageSize: query.value.pageSize }
    if (query.value.keyword) params.keyword = query.value.keyword
    if (query.value.category) params.category = query.value.category
    const d = await request.get('/admin/ai/course', { params })
    rows.value = d.list || []
    total.value = d.total || 0
  } finally { loading.value = false }
}

function search() { query.value.page = 1; load() }

async function adopt(row) {
  await ElMessageBox.confirm(`将「${row.name}」转正为公开课程？`, '确认', { type: 'warning' })
  await request.post(`/admin/ai/course/${row.id}/adopt`)
  ElMessage.success('已转正')
  load()
}

async function remove(row) {
  await ElMessageBox.confirm(`清理「${row.name}」后不可恢复（逻辑删 + 移除动作关联），确定？`, '危险操作', { type: 'warning' })
  await request.delete(`/admin/ai/course/${row.id}`)
  ElMessage.success('已清理')
  load()
}

async function batchAdopt() {
  const ids = selection.value.map(r => r.id)
  await ElMessageBox.confirm(`批量转正 ${ids.length} 条课程？`, '确认', { type: 'warning' })
  const r = await request.post('/admin/ai/course/adopt-batch', { ids })
  ElMessage.success(`已转正 ${r.affected} 条`)
  load()
}

async function batchDelete() {
  const ids = selection.value.map(r => r.id)
  await ElMessageBox.confirm(`批量清理 ${ids.length} 条课程，不可恢复，确定？`, '危险操作', { type: 'warning' })
  const r = await request.post('/admin/ai/course/delete-batch', { ids })
  ElMessage.success(`已清理 ${r.affected} 条`)
  load()
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; align-items: center; margin-bottom: 14px; }
.spacer { flex: 1; }
</style>
