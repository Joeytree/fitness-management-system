<template>
  <div class="page-card">
    <div class="toolbar">
      <el-select v-model="status" placeholder="全部状态" clearable style="width:150px" @change="load">
        <el-option label="待接单" :value="0" />
        <el-option label="处理中" :value="1" />
        <el-option label="已回复" :value="2" />
        <el-option label="已关闭" :value="3" />
      </el-select>
      <div class="spacer"></div>
      <el-button @click="load">刷新</el-button>
    </div>

    <el-table :data="rows" stripe v-loading="loading">
      <el-table-column prop="question" label="用户问题" min-width="240" show-overflow-tooltip />
      <el-table-column prop="aiAnswer" label="AI 原答复" min-width="260" show-overflow-tooltip />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="['info','warning','success',''][row.status]" size="small" effect="light">
            {{ { 0: '待接单', 1: '处理中', 2: '已回复', 3: '已关闭' }[row.status] }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="提交时间" width="170" />
      <el-table-column label="操作" width="230" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" :disabled="row.status !== 0" @click="accept(row)">接单</el-button>
          <el-button link type="primary" size="small" :disabled="row.status === 3" @click="openReply(row)">回复</el-button>
          <el-button link type="danger" size="small" :disabled="row.status === 3" @click="close(row)">关闭</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination background layout="total, prev, pager, next" :total="total" :page-size="10" :current-page="page"
                   @current-change="p => { page = p; load() }" style="margin-top:14px;justify-content:flex-end" />

    <el-dialog v-model="replyVisible" title="回复用户" width="560px">
      <el-alert type="info" :closable="false" show-icon :title="current.question || ''" style="margin-bottom:10px" />
      <el-input v-model="answer" type="textarea" :rows="5" placeholder="给出可执行建议；涉及伤病请先建议就医" />
      <template #footer>
        <el-button @click="replyVisible = false">取消</el-button>
        <el-button type="primary" @click="reply">发送回复</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../../api/request'

const rows = ref([]); const total = ref(0); const page = ref(1)
const status = ref(null); const loading = ref(false)
const replyVisible = ref(false); const current = ref({}); const answer = ref('')

async function load() {
  loading.value = true
  try {
    const params = { page: page.value, pageSize: 10 }
    if (status.value !== null && status.value !== '') params.status = status.value
    const d = await request.get('/admin/ai/handoff', { params })
    rows.value = d.list || []; total.value = d.total || 0
  } finally { loading.value = false }
}

async function accept(row) {
  await request.put(`/admin/ai/handoff/${row.id}/accept`)
  ElMessage.success('已接单')
  load()
}

function openReply(row) { current.value = row; answer.value = row.coachAnswer || ''; replyVisible.value = true }

async function reply() {
  if (!answer.value.trim()) return ElMessage.warning('请填写回复')
  await request.put(`/admin/ai/handoff/${current.value.id}/reply`, { answer: answer.value.trim() })
  ElMessage.success('已回复')
  replyVisible.value = false
  load()
}

async function close(row) {
  await ElMessageBox.confirm('关闭后用户不再等待回复，确定？', '确认', { type: 'warning' })
  await request.put(`/admin/ai/handoff/${row.id}/close`)
  ElMessage.success('已关闭')
  load()
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; align-items: center; margin-bottom: 14px; }
.spacer { flex: 1; }
</style>
