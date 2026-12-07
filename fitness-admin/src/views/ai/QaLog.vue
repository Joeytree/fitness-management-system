<template>
  <div class="page-card">
    <div class="toolbar">
      <el-select v-model="answerType" placeholder="全部类型" clearable style="width:160px" @change="reload">
        <el-option label="知识命中" :value="1" />
        <el-option label="RAG 生成" :value="2" />
        <el-option label="规则兜底" :value="3" />
        <el-option label="拒答" :value="4" />
        <el-option label="安全拦截" :value="5" />
        <el-option label="闲聊" :value="6" />
      </el-select>
      <el-input v-model="userIdText" placeholder="用户 ID（可选）" clearable style="width:170px" @change="reload" />
      <div class="spacer"></div>
      <span class="hint">共 {{ total }} 条 · 点击行查看命中证据</span>
      <el-button @click="reload">刷新</el-button>
    </div>

    <el-table :data="rows" stripe v-loading="loading" @row-click="openDetail" style="cursor:pointer">
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="userId" label="用户" width="80" />
      <el-table-column prop="question" label="提问" min-width="260" show-overflow-tooltip />
      <el-table-column label="类型" width="110">
        <template #default="{ row }">
          <el-tag :type="typeTag(row.answerType)" size="small" effect="light">{{ typeText(row.answerType) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="confidence" label="置信度" width="90">
        <template #default="{ row }">{{ Number(row.confidence || 0).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column label="引用" width="80">
        <template #default="{ row }">
          <el-tag v-if="row.cited" type="success" size="small" effect="plain">有</el-tag>
          <span v-else class="muted">无</span>
        </template>
      </el-table-column>
      <el-table-column prop="latencyMs" label="耗时" width="90">
        <template #default="{ row }">{{ row.latencyMs }}ms</template>
      </el-table-column>
      <el-table-column label="反馈" width="90">
        <template #default="{ row }">
          <span :class="fbClass(row.feedback)">{{ fbText(row.feedback) }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="时间" width="170" />
    </el-table>

    <el-pagination background layout="total, prev, pager, next" :total="total" :page-size="pageSize"
                   :current-page="page" @current-change="p => { page = p; load() }"
                   style="margin-top:14px;justify-content:flex-end" />

    <el-drawer v-model="drawer" title="问答明细" size="620px">
      <div v-if="detail.log" class="detail">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="记录 ID">{{ detail.log.id }}</el-descriptions-item>
          <el-descriptions-item label="用户 ID">{{ detail.log.userId }}</el-descriptions-item>
          <el-descriptions-item label="类型">{{ typeText(detail.log.answerType) }}</el-descriptions-item>
          <el-descriptions-item label="意图">{{ detail.log.intent || '—' }}</el-descriptions-item>
          <el-descriptions-item label="置信度">{{ Number(detail.log.confidence || 0).toFixed(3) }}</el-descriptions-item>
          <el-descriptions-item label="命中最高分">{{ Number(detail.log.topScore || 0).toFixed(3) }}</el-descriptions-item>
          <el-descriptions-item label="模型">{{ detail.log.model || '未调用' }}</el-descriptions-item>
          <el-descriptions-item label="延迟">{{ detail.log.latencyMs }}ms</el-descriptions-item>
          <el-descriptions-item label="会话">{{ detail.log.sessionId || '—' }}</el-descriptions-item>
          <el-descriptions-item label="时间">{{ detail.log.createTime }}</el-descriptions-item>
          <el-descriptions-item label="问题" :span="2">{{ detail.log.question }}</el-descriptions-item>
          <el-descriptions-item label="答案" :span="2">
            <div class="answer">{{ detail.log.answer }}</div>
          </el-descriptions-item>
        </el-descriptions>

        <div class="ref-title">命中证据（{{ (detail.references || []).length }}）</div>
        <el-empty v-if="!detail.references || !detail.references.length" description="本次未命中任何知识" :image-size="70" />
        <div v-for="(r, i) in detail.references" :key="r.chunkId" class="ref-card">
          <div class="ref-head">
            <el-tag size="small" effect="plain">[{{ i + 1 }}]</el-tag>
            <b>{{ r.title }}</b>
            <el-tag size="small" :type="r.sourceType === 1 ? 'success' : 'warning'" effect="plain">
              {{ r.sourceType === 1 ? 'FAQ' : '文档' }}
            </el-tag>
          </div>
          <div class="ref-body">{{ r.content }}</div>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import request from '../../api/request'

const rows = ref([]); const total = ref(0); const page = ref(1); const pageSize = 10
const answerType = ref(null); const userIdText = ref('')
const loading = ref(false)
const drawer = ref(false); const detail = ref({})

const TYPE = { 1: '知识命中', 2: 'RAG 生成', 3: '规则兜底', 4: '拒答', 5: '安全拦截', 6: '闲聊' }
const TYPE_TAG = { 1: 'success', 2: 'primary', 3: 'warning', 4: 'danger', 5: 'info', 6: 'info' }

function typeText(v) { return TYPE[v] || '—' }
function typeTag(v) { return TYPE_TAG[v] || 'info' }
function fbText(v) { return { 0: '未评价', 1: '有用', 2: '无用' }[v] || '未评价' }
function fbClass(v) { return v === 1 ? 'fb-good' : (v === 2 ? 'fb-bad' : 'muted') }

async function load() {
  loading.value = true
  try {
    const params = { page: page.value, pageSize }
    if (answerType.value) params.answerType = answerType.value
    if (userIdText.value) params.userId = userIdText.value.trim()
    const d = await request.get('/admin/ai/qa/log', { params })
    rows.value = d.list || []; total.value = d.total || 0
  } finally { loading.value = false }
}

function reload() { page.value = 1; load() }

async function openDetail(row) {
  drawer.value = true
  detail.value = {}
  const d = await request.get(`/admin/ai/qa/log/${row.id}`)
  detail.value = d || {}
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 14px; }
.spacer { flex: 1; }
.hint { font-size: 12px; color: #909399; }
.muted { color: #c0c4cc; }
.fb-good { color: #67c23a; }
.fb-bad { color: #f56c6c; }
.detail { padding: 0 4px; }
.answer { white-space: pre-wrap; line-height: 1.7; }
.ref-title { margin: 20px 0 10px; font-weight: 600; font-size: 14px; }
.ref-card { border: 1px solid #ebeef5; border-radius: 6px; padding: 12px; margin-bottom: 10px; background: #fafcfa; }
.ref-head { display: flex; align-items: center; gap: 8px; margin-bottom: 8px; }
.ref-body { font-size: 13px; color: #606266; line-height: 1.7; white-space: pre-wrap; }
</style>
