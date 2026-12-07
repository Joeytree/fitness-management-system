<template>
  <div class="page-card">
    <div class="stats">
      <span>词条总数 <b>{{ stats.total }}</b></span>
      <span>已启用 <b>{{ stats.enabled }}</b></span>
      <span>待复核拦截 <b class="warn">{{ stats.pendingReview }}</b></span>
      <span class="muted">词库修改后最多 30 秒生效；白名单短语命中时该词不拦截</span>
    </div>

    <el-tabs v-model="tab">
      <!-- 词库 -->
      <el-tab-pane label="风险词库" name="word">
        <div class="toolbar">
          <el-input v-model="q.keyword" placeholder="搜索词条" clearable style="width:200px" @keyup.enter="loadWords" />
          <el-select v-model="q.category" placeholder="全部分类" clearable style="width:150px;margin-left:10px">
            <el-option v-for="c in categories" :key="c.value" :label="c.label" :value="c.value" />
          </el-select>
          <el-button type="primary" style="margin-left:10px" @click="loadWords">查询</el-button>
          <div class="spacer"></div>
          <el-button type="primary" @click="openForm()">+ 新增词条</el-button>
        </div>

        <el-table :data="words" stripe v-loading="loadingWord">
          <el-table-column prop="word" label="风险词" width="160" />
          <el-table-column label="分类" width="120">
            <template #default="{ row }">{{ catLabel(row.category) }}</template>
          </el-table-column>
          <el-table-column label="风险等级" width="110">
            <template #default="{ row }">
              <el-tag :type="['','info','warning','danger'][row.riskLevel]" size="small" effect="light">
                {{ ['', '低', '中', '高'][row.riskLevel] }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="whitelistPhrase" label="白名单短语" min-width="150" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-switch :model-value="row.enabled === 1" @change="toggle(row)" />
            </template>
          </el-table-column>
          <el-table-column prop="note" label="备注" min-width="140" show-overflow-tooltip />
          <el-table-column label="操作" width="150" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openForm(row)">编辑</el-button>
              <el-button link type="danger" size="small" @click="remove(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination background layout="total, prev, pager, next" :total="totalWord" :page-size="q.pageSize"
                       :current-page="q.page" @current-change="p => { q.page = p; loadWords() }"
                       style="margin-top:12px;justify-content:flex-end" />
      </el-tab-pane>

      <!-- 拦截记录 -->
      <el-tab-pane label="拦截记录" name="log">
        <div class="toolbar">
          <el-select v-model="q.reviewStatus" placeholder="全部" clearable style="width:160px" @change="loadLogs">
            <el-option label="未复核" :value="0" />
            <el-option label="拦截正确" :value="1" />
            <el-option label="误拦" :value="2" />
          </el-select>
          <div class="spacer"></div>
          <el-button @click="loadLogs">刷新</el-button>
        </div>

        <el-table :data="logs" stripe v-loading="loadingLog">
          <el-table-column prop="question" label="用户提问" min-width="260" show-overflow-tooltip />
          <el-table-column prop="hitWord" label="命中词" width="120" />
          <el-table-column label="层级" width="110">
            <template #default="{ row }">{{ row.layer === 1 ? '关键词' : 'LLM 分类' }}</template>
          </el-table-column>
          <el-table-column label="复核" width="110">
            <template #default="{ row }">
              <el-tag :type="['info','success','danger'][row.reviewStatus]" size="small" effect="light">
                {{ ['未复核', '拦截正确', '误拦'][row.reviewStatus] }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="时间" width="170" />
          <el-table-column label="操作" width="170" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" :disabled="row.reviewStatus !== 0" @click="review(row, 1)">正确</el-button>
              <el-button link type="danger" size="small" :disabled="row.reviewStatus !== 0" @click="review(row, 2)">误拦</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination background layout="total, prev, pager, next" :total="totalLog" :page-size="10" :current-page="logPage"
                       @current-change="p => { logPage = p; loadLogs() }" style="margin-top:12px;justify-content:flex-end" />
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="formVisible" :title="form.id ? '编辑词条' : '新增词条'" width="520px">
      <el-form :model="form" label-width="96px">
        <el-form-item label="风险词" required><el-input v-model="form.word" placeholder="如：腰伤" /></el-form-item>
        <el-form-item label="分类">
          <el-select v-model="form.category" style="width:100%">
            <el-option v-for="c in categories" :key="c.value" :label="c.label" :value="c.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="风险等级">
          <el-radio-group v-model="form.riskLevel">
            <el-radio :value="1">低</el-radio><el-radio :value="2">中</el-radio><el-radio :value="3">高</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="白名单短语">
          <el-input v-model="form.whitelistPhrase" placeholder="可选：出现该短语时不算命中，如「没有受伤」" />
        </el-form-item>
        <el-form-item label="备注"><el-input v-model="form.note" /></el-form-item>
        <el-form-item label="启用"><el-switch v-model="form.enabled" :active-value="1" :inactive-value="0" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../../api/request'

const categories = [
  { value: 'INJURY', label: '伤病处理' },
  { value: 'MEDICINE', label: '用药/补剂' },
  { value: 'DIET', label: '极端减食' },
  { value: 'MINOR', label: '未成年' },
  { value: 'PREGNANCY', label: '孕产' },
  { value: 'OTHER', label: '其他' }
]
const catLabel = v => categories.find(c => c.value === v)?.label || v || '其他'

const tab = ref('word')
const stats = ref({ total: 0, enabled: 0, pendingReview: 0 })
const words = ref([]); const totalWord = ref(0)
const logs = ref([]); const totalLog = ref(0); const logPage = ref(1)
const loadingWord = ref(false); const loadingLog = ref(false)
const q = ref({ keyword: '', category: '', enabled: null, page: 1, pageSize: 10, reviewStatus: null })
const formVisible = ref(false); const form = ref(emptyForm())

function emptyForm() {
  return { id: null, word: '', category: 'INJURY', riskLevel: 2, whitelistPhrase: '', note: '', enabled: 1 }
}

async function loadStats() { stats.value = await request.get('/admin/ai/safety/stats') }

async function loadWords() {
  loadingWord.value = true
  try {
    const params = { page: q.value.page, pageSize: q.value.pageSize }
    if (q.value.keyword) params.keyword = q.value.keyword
    if (q.value.category) params.category = q.value.category
    if (q.value.enabled !== null && q.value.enabled !== '') params.enabled = q.value.enabled
    const d = await request.get('/admin/ai/safety/word', { params })
    words.value = d.list || []; totalWord.value = d.total || 0
  } finally { loadingWord.value = false }
}

async function loadLogs() {
  loadingLog.value = true
  try {
    const params = { page: logPage.value, pageSize: 10 }
    if (q.value.reviewStatus !== null && q.value.reviewStatus !== '') params.reviewStatus = q.value.reviewStatus
    const d = await request.get('/admin/ai/safety/log', { params })
    logs.value = d.list || []; totalLog.value = d.total || 0
  } finally { loadingLog.value = false }
}

function openForm(row) {
  form.value = row ? { ...row } : emptyForm()
  formVisible.value = true
}

async function save() {
  if (!form.value.word) return ElMessage.warning('请填写风险词')
  const payload = { ...form.value }
  delete payload.id
  delete payload.createTime
  delete payload.createBy
  if (form.value.id) await request.put(`/admin/ai/safety/word/${form.value.id}`, payload)
  else await request.post('/admin/ai/safety/word', payload)
  ElMessage.success('已保存，30 秒内生效')
  formVisible.value = false
  loadWords(); loadStats()
}

async function toggle(row) {
  await request.post(`/admin/ai/safety/word/${row.id}/toggle`)
  ElMessage.success('状态已切换')
  loadWords(); loadStats()
}

async function remove(row) {
  await ElMessageBox.confirm(`删除「${row.word}」后该词不再拦截，确定？`, '确认', { type: 'warning' })
  await request.delete(`/admin/ai/safety/word/${row.id}`)
  ElMessage.success('已删除')
  loadWords(); loadStats()
}

async function review(row, status) {
  await request.put(`/admin/ai/safety/log/${row.id}/review`, null, { params: { status } })
  ElMessage.success(status === 1 ? '已标记为正确拦截' : '已标记为误拦')
  loadLogs(); loadStats()
}

onMounted(() => { loadStats(); loadWords(); loadLogs() })
</script>

<style scoped>
.stats { display: flex; gap: 24px; align-items: center; font-size: 13px; color: #4b5563; margin-bottom: 10px; }
.stats b { font-size: 16px; color: #1f2d3d; }
.stats b.warn { color: #e0a33c; }
.toolbar { display: flex; align-items: center; margin: 8px 0 14px; }
.spacer { flex: 1; }
.muted { color: #98a0ad; font-size: 12px; }
</style>
