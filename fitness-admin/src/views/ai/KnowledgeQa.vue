<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="query.keyword" placeholder="搜索问题 / 答案 / 关键词" clearable style="width:260px" @keyup.enter="search" />
      <el-select v-model="query.category" placeholder="全部分类" clearable style="width:150px;margin-left:10px">
        <el-option v-for="c in categories" :key="c.category" :label="c.category" :value="c.category" />
      </el-select>
      <el-select v-model="query.status" placeholder="全部状态" clearable style="width:130px;margin-left:10px">
        <el-option label="已发布" :value="1" />
        <el-option label="草稿/下架" :value="0" />
      </el-select>
      <el-button type="primary" style="margin-left:10px" @click="search">查询</el-button>
      <div class="spacer"></div>
      <el-button type="primary" @click="openForm()">+ 新增知识</el-button>
    </div>

    <el-table :data="rows" stripe v-loading="loading">
      <el-table-column label="问题" min-width="260">
        <template #default="{ row }">
          <div style="font-weight:600">{{ row.question }}</div>
          <div class="muted-line">{{ (row.answer || '').slice(0, 60) }}</div>
        </template>
      </el-table-column>
      <el-table-column prop="category" label="分类" width="120" />
      <el-table-column label="关键词" min-width="160">
        <template #default="{ row }"><span class="muted-line">{{ row.keywords || '—' }}</span></template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small" effect="light">
            {{ row.status === 1 ? '已发布' : '草稿' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="version" label="版本" width="80" />
      <el-table-column prop="updateTime" label="更新时间" width="170" />
      <el-table-column label="操作" width="260" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="toggle(row)">{{ row.status === 1 ? '下架' : '发布' }}</el-button>
          <el-button link type="primary" size="small" @click="openForm(row)">编辑</el-button>
          <el-button link type="primary" size="small" @click="showVersions(row)">版本</el-button>
          <el-button link type="danger" size="small" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination background layout="total, prev, pager, next" :total="total" :page-size="query.pageSize"
                   :current-page="query.page" @current-change="p => { query.page = p; load() }"
                   style="margin-top:14px;justify-content:flex-end" />

    <!-- 新增/编辑 -->
    <el-dialog v-model="formVisible" :title="form.id ? '编辑知识' : '新增知识'" width="680px">
      <el-form :model="form" label-width="88px">
        <el-form-item label="问题" required>
          <el-input v-model="form.question" placeholder="用户可能怎么问，如：增肌每天要吃多少蛋白质？" />
        </el-form-item>
        <el-form-item label="答案" required>
          <el-input v-model="form.answer" type="textarea" :rows="5" placeholder="标准答复，建议 100~300 字，含关键数字与边界条件" />
        </el-form-item>
        <el-form-item label="分类">
          <el-select v-model="form.category" filterable allow-create default-first-option style="width:100%">
            <el-option v-for="c in categories" :key="c.category" :label="c.category" :value="c.category" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键词">
          <el-input v-model="form.keywords" placeholder="逗号分隔，用于检索加权，如：蛋白质,摄入,增肌" />
        </el-form-item>
        <el-form-item label="同义问法">
          <el-input v-model="form.synonyms" placeholder="逗号分隔，如：每天蛋白质吃多少,蛋白质摄入量" />
        </el-form-item>
        <el-form-item label="来源">
          <el-input v-model="form.source" placeholder="如：运动营养学 / 中国居民膳食指南" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="0">草稿</el-radio>
            <el-radio :value="1">直接发布</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <!-- 版本 -->
    <el-drawer v-model="verVisible" title="版本历史" size="420px">
      <el-timeline>
        <el-timeline-item v-for="v in versions" :key="v.id" :timestamp="v.createTime" placement="top">
          <div style="display:flex;justify-content:space-between;align-items:center">
            <span style="font-weight:600">v{{ v.version }}</span>
            <el-button link type="primary" size="small" :disabled="v.version === currentVersion" @click="rollback(v)">回滚</el-button>
          </div>
          <div class="muted-line">{{ shortSnap(v.snapshot) }}</div>
        </el-timeline-item>
      </el-timeline>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../../api/request'

const rows = ref([])
const total = ref(0)
const loading = ref(false)
const categories = ref([])
const route = useRoute()
const query = ref({ keyword: '', category: '', status: null, page: 1, pageSize: 10 })

const formVisible = ref(false)
const form = ref(emptyForm())
const verVisible = ref(false)
const versions = ref([])
const currentVersion = ref(0)

function emptyForm() {
  return { id: null, question: '', answer: '', category: '', keywords: '', synonyms: '', source: '', status: 0 }
}

async function load() {
  loading.value = true
  try {
    const params = { page: query.value.page, pageSize: query.value.pageSize }
    if (query.value.keyword) params.keyword = query.value.keyword
    if (query.value.category) params.category = query.value.category
    if (query.value.status !== null && query.value.status !== '') params.status = query.value.status
    const data = await request.get('/admin/ai/knowledge/qa', { params })
    rows.value = data.list || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function search() { query.value.page = 1; load() }

function openForm(row) {
  form.value = row ? { ...emptyForm(), ...row } : emptyForm()
  formVisible.value = true
}

async function save() {
  if (!form.value.question || !form.value.answer) return ElMessage.warning('问题与答案必填')
  const payload = { ...form.value }
  delete payload.id
  delete payload.version
  delete payload.updateTime
  delete payload.createTime
  if (form.value.id) await request.put(`/admin/ai/knowledge/qa/${form.value.id}`, payload)
  else await request.post('/admin/ai/knowledge/qa', payload)
  ElMessage.success('已保存')
  formVisible.value = false
  load()
}

async function toggle(row) {
  await request.put(`/admin/ai/knowledge/qa/${row.id}/status`, null, { params: { status: row.status === 1 ? 0 : 1 } })
  ElMessage.success(row.status === 1 ? '已下架（检索立即失效）' : '已发布（可被检索到）')
  load()
}

async function remove(row) {
  await ElMessageBox.confirm('删除会同时移除检索切片与版本历史，确定？', '删除确认', { type: 'warning' })
  await request.delete(`/admin/ai/knowledge/qa/${row.id}`)
  ElMessage.success('已删除')
  load()
}

async function showVersions(row) {
  versions.value = await request.get(`/admin/ai/knowledge/qa/${row.id}/versions`)
  currentVersion.value = row.version
  verVisible.value = true
}

async function rollback(v) {
  await request.post(`/admin/ai/knowledge/qa/${versions.value[0].qaId}/rollback`, null, { params: { version: v.version } })
  ElMessage.success(`已回滚到 v${v.version}（生成新版本）`)
  verVisible.value = false
  load()
}

function shortSnap(s) {
  try {
    const o = JSON.parse(s)
    return (o.question || '') + ' · ' + (o.answer || '').slice(0, 40)
  } catch (e) { return s }
}

onMounted(async () => {
  if (route.query.category) query.value.category = route.query.category
  categories.value = await request.get('/admin/ai/knowledge/categories')
  load()
})
</script>

<style scoped>
.toolbar { display: flex; align-items: center; margin-bottom: 14px; }
.spacer { flex: 1; }
.muted-line { color: #98a0ad; font-size: 12px; margin-top: 2px; }
</style>
