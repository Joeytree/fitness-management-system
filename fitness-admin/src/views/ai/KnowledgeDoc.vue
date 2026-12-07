<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="query.keyword" placeholder="搜索文档标题" clearable style="width:240px" @keyup.enter="search" />
      <el-select v-model="query.category" placeholder="全部分类" clearable style="width:150px;margin-left:10px">
        <el-option v-for="c in categories" :key="c.category" :label="c.category" :value="c.category" />
      </el-select>
      <el-select v-model="query.status" placeholder="全部状态" clearable style="width:130px;margin-left:10px">
        <el-option label="草稿" :value="0" />
        <el-option label="已发布" :value="2" />
        <el-option label="已下架" :value="3" />
      </el-select>
      <el-button type="primary" style="margin-left:10px" @click="search">查询</el-button>
      <div class="spacer"></div>
      <el-button type="primary" @click="openUpload">+ 导入文档</el-button>
    </div>

    <el-alert type="info" :closable="false" show-icon
              title="支持 md / txt / csv（≤2MB）；PDF、Word 请先转成文本再上传。导入后为草稿，发布后切片才参与检索。"
              style="margin-bottom:12px" />

    <el-table :data="rows" stripe v-loading="loading">
      <el-table-column prop="title" label="文档标题" min-width="240" />
      <el-table-column prop="category" label="分类" width="120" />
      <el-table-column prop="fileType" label="类型" width="80" />
      <el-table-column label="大小" width="100">
        <template #default="{ row }">{{ ((row.fileSize || 0) / 1024).toFixed(1) }} KB</template>
      </el-table-column>
      <el-table-column prop="chunkCount" label="切片" width="80" />
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)" size="small" effect="light">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="导入时间" width="170" />
      <el-table-column label="操作" width="210" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="toggle(row)">{{ row.status === 2 ? '下架' : '发布' }}</el-button>
          <el-button link type="primary" size="small" @click="viewText(row)">查看</el-button>
          <el-button link type="danger" size="small" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination background layout="total, prev, pager, next" :total="total" :page-size="query.pageSize"
                   :current-page="query.page" @current-change="p => { query.page = p; load() }"
                   style="margin-top:14px;justify-content:flex-end" />

    <el-dialog v-model="uploadVisible" title="导入知识文档" width="560px">
      <el-upload drag :auto-upload="false" :limit="1" :on-change="onFileChange" :on-remove="() => file = null" :file-list="fileList">
        <div style="padding:18px 0">
          <div style="font-size:28px">📄</div>
          <div>把文件拖到这里，或点击选择</div>
          <div class="muted-line">md / txt / csv，≤2MB</div>
        </div>
      </el-upload>
      <el-form :model="uploadForm" label-width="80px" style="margin-top:14px">
        <el-form-item label="标题"><el-input v-model="uploadForm.title" placeholder="留空则用文件名" /></el-form-item>
        <el-form-item label="分类">
          <el-select v-model="uploadForm.category" filterable allow-create default-first-option style="width:100%">
            <el-option v-for="c in categories" :key="c.category" :label="c.category" :value="c.category" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="uploadVisible = false">取消</el-button>
        <el-button type="primary" :loading="uploading" @click="submitUpload">开始导入并切片</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="textVisible" :title="textTitle" width="720px">
      <pre style="max-height:460px;overflow:auto;white-space:pre-wrap;font-size:12px;line-height:1.7">{{ textContent }}</pre>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../../api/request'

const rows = ref([])
const total = ref(0)
const loading = ref(false)
const categories = ref([])
const query = ref({ keyword: '', category: '', status: null, page: 1, pageSize: 10 })

const uploadVisible = ref(false)
const uploading = ref(false)
const file = ref(null)
const fileList = ref([])
const uploadForm = ref({ title: '', category: '' })

const textVisible = ref(false)
const textTitle = ref('')
const textContent = ref('')

function statusText(s) { return { 0: '草稿', 2: '已发布', 3: '已下架' }[s] || '未知' }
function statusType(s) { return s === 2 ? 'success' : (s === 3 ? 'warning' : 'info') }

async function load() {
  loading.value = true
  try {
    const params = { page: query.value.page, pageSize: query.value.pageSize }
    if (query.value.keyword) params.keyword = query.value.keyword
    if (query.value.category) params.category = query.value.category
    if (query.value.status !== null && query.value.status !== '') params.status = query.value.status
    const data = await request.get('/admin/ai/knowledge/doc', { params })
    rows.value = data.list || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function search() { query.value.page = 1; load() }

function openUpload() {
  file.value = null
  fileList.value = []
  uploadForm.value = { title: '', category: '' }
  uploadVisible.value = true
}

function onFileChange(f, list) {
  file.value = f.raw
  fileList.value = list.slice(-1)
}

async function submitUpload() {
  if (!file.value) return ElMessage.warning('请选择文件')
  const fd = new FormData()
  fd.append('file', file.value)
  if (uploadForm.value.title) fd.append('title', uploadForm.value.title)
  if (uploadForm.value.category) fd.append('category', uploadForm.value.category)
  uploading.value = true
  try {
    const r = await request.post('/admin/ai/knowledge/doc/upload', fd, { headers: { 'Content-Type': 'multipart/form-data' } })
    ElMessage.success(`导入成功，已切分为多个片段（id=${r.id}），发布后生效`)
    uploadVisible.value = false
    load()
  } finally {
    uploading.value = false
  }
}

async function toggle(row) {
  await request.put(`/admin/ai/knowledge/doc/${row.id}/status`, null, { params: { status: row.status === 2 ? 3 : 2 } })
  ElMessage.success(row.status === 2 ? '已下架' : '已发布')
  load()
}

async function viewText(row) {
  const d = await request.get(`/admin/ai/knowledge/doc/${row.id}`)
  textTitle.value = d.title
  textContent.value = d.contentText || '（无正文）'
  textVisible.value = true
}

async function remove(row) {
  await ElMessageBox.confirm('删除文档会同时移除其全部切片，确定？', '删除确认', { type: 'warning' })
  await request.delete(`/admin/ai/knowledge/doc/${row.id}`)
  ElMessage.success('已删除')
  load()
}

onMounted(async () => {
  categories.value = await request.get('/admin/ai/knowledge/categories')
  load()
})
</script>

<style scoped>
.toolbar { display: flex; align-items: center; margin-bottom: 14px; }
.spacer { flex: 1; }
.muted-line { color: #98a0ad; font-size: 12px; margin-top: 4px; }
</style>
