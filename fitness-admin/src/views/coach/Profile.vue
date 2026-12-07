<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="q.keyword" placeholder="教练姓名/账号" clearable style="width:200px" @keyup.enter="search" />
      <el-select v-model="q.auditStatus" placeholder="审核状态" clearable style="width:130px;margin-left:10px" @change="search">
        <el-option label="待审核" :value="0" />
        <el-option label="已通过" :value="1" />
        <el-option label="已驳回" :value="2" />
      </el-select>
      <el-select v-model="q.acceptStatus" placeholder="接单状态" clearable style="width:130px;margin-left:10px" @change="search">
        <el-option label="接单中" :value="1" />
        <el-option label="已暂停" :value="0" />
      </el-select>
      <el-button type="primary" style="margin-left:10px" @click="search">查询</el-button>
      <div class="spacer"></div>
      <span class="muted">审核通过后教练才会出现在小程序教练市场</span>
    </div>

    <el-table :data="rows" stripe v-loading="loading">
      <el-table-column label="教练" min-width="180">
        <template #default="{ row }">
          <div style="font-weight:600">{{ row.nickname || row.username }}</div>
          <div class="muted">{{ row.username }}</div>
        </template>
      </el-table-column>
      <el-table-column label="擅长" min-width="160">
        <template #default="{ row }">
          <template v-if="row.specialties">
            <el-tag v-for="s in String(row.specialties).split(',')" :key="s" size="small" effect="light" style="margin-right:4px">{{ s }}</el-tag>
          </template>
          <span v-else class="muted">未填写</span>
        </template>
      </el-table-column>
      <el-table-column label="简介" min-width="200">
        <template #default="{ row }">
          <span v-if="row.intro">{{ row.intro.slice(0, 40) }}{{ row.intro.length > 40 ? '…' : '' }}</span>
          <span v-else class="danger-text">未填写（不可通过审核）</span>
        </template>
      </el-table-column>
      <el-table-column prop="studentCount" label="带教" width="80" />
      <el-table-column prop="maxStudents" label="上限" width="80" />
      <el-table-column label="接单" width="90">
        <template #default="{ row }">
          <el-tag :type="row.acceptStatus === 0 ? 'info' : 'success'" size="small" effect="light">
            {{ row.acceptStatus === 0 ? '已暂停' : '接单中' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="审核" width="100">
        <template #default="{ row }">
          <el-tag :type="['warning', 'success', 'danger'][row.auditStatus || 0]" size="small" effect="light">
            {{ ['待审核', '已通过', '已驳回'][row.auditStatus || 0] }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="210" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openAudit(row)">审核</el-button>
          <el-button link type="primary" size="small" @click="openEdit(row)">限额/接单</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination background layout="total, prev, pager, next" :total="total" :page-size="q.pageSize"
                   :current-page="q.page" @current-change="p => { q.page = p; load() }"
                   style="margin-top:14px;justify-content:flex-end" />

    <el-dialog v-model="auditVisible" :title="'资质审核 · ' + (current.nickname || '')" width="620px">
      <el-descriptions :column="2" border size="small" style="margin-bottom:14px">
        <el-descriptions-item label="擅长">{{ current.specialties || '未填写' }}</el-descriptions-item>
        <el-descriptions-item label="从业年限">{{ current.years || '—' }} 年</el-descriptions-item>
        <el-descriptions-item label="证书" :span="2">{{ current.certificates || '未填写' }}</el-descriptions-item>
        <el-descriptions-item label="简介" :span="2">
          <div :class="{ 'danger-text': !current.intro || current.intro.length < 50 }">
            {{ current.intro || '未填写' }}
            <span class="muted" v-if="current.intro">（{{ current.intro.length }} 字）</span>
          </div>
        </el-descriptions-item>
      </el-descriptions>
      <el-alert v-if="!canPass" type="warning" :closable="false" show-icon
                title="通过前请确认：擅长领域已填、简介不少于 50 字" style="margin-bottom:12px" />
      <el-input v-model="auditNote" type="textarea" :rows="2" placeholder="审核意见 / 驳回理由（会展示给教练）" />
      <template #footer>
        <el-button @click="auditVisible = false">取消</el-button>
        <el-button type="danger" plain @click="audit(2)">驳回</el-button>
        <el-button type="primary" :disabled="!canPass" @click="audit(1)">通过并上架</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editVisible" title="服务上限与接单" width="480px">
      <el-form label-width="100px">
        <el-form-item label="服务上限">
          <el-input-number v-model="editForm.maxStudents" :min="1" :max="200" />
          <span class="muted" style="margin-left:8px">当前带教 {{ current.studentCount }} 人</span>
        </el-form-item>
        <el-form-item label="接单状态">
          <el-switch v-model="editForm.acceptStatus" :active-value="1" :inactive-value="0"
                     active-text="接单中" inactive-text="已暂停" />
        </el-form-item>
        <el-form-item label="擅长领域">
          <el-input v-model="editForm.specialties" placeholder="逗号分隔，如：增肌,减脂" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../../api/request'

const rows = ref([])
const total = ref(0)
const loading = ref(false)
const q = ref({ keyword: '', auditStatus: null, acceptStatus: null, page: 1, pageSize: 10 })

const auditVisible = ref(false)
const editVisible = ref(false)
const current = ref({})
const auditNote = ref('')
const editForm = ref({ maxStudents: 50, acceptStatus: 1, specialties: '' })

const canPass = computed(() => {
  const c = current.value
  return !!(c.specialties && c.intro && c.intro.trim().length >= 50)
})

async function load() {
  loading.value = true
  try {
    const params = { page: q.value.page, pageSize: q.value.pageSize }
    if (q.value.keyword) params.keyword = q.value.keyword
    if (q.value.auditStatus !== null && q.value.auditStatus !== '') params.auditStatus = q.value.auditStatus
    if (q.value.acceptStatus !== null && q.value.acceptStatus !== '') params.acceptStatus = q.value.acceptStatus
    const d = await request.get('/admin/coach/profile', { params })
    rows.value = d.list || []
    total.value = d.total || 0
  } finally { loading.value = false }
}

function search() { q.value.page = 1; load() }

function openAudit(row) {
  current.value = row
  auditNote.value = row.auditNote || ''
  auditVisible.value = true
}

async function audit(status) {
  await request.put(`/admin/coach/profile/${current.value.coachId}/audit`, { status, note: auditNote.value })
  ElMessage.success(status === 1 ? '已通过，教练已上架' : '已驳回')
  auditVisible.value = false
  load()
}

function openEdit(row) {
  current.value = row
  editForm.value = {
    maxStudents: row.maxStudents || 50,
    acceptStatus: row.acceptStatus === 0 ? 0 : 1,
    specialties: row.specialties || ''
  }
  editVisible.value = true
}

async function saveEdit() {
  await request.put(`/admin/coach/profile/${current.value.coachId}`, editForm.value)
  ElMessage.success('已保存')
  editVisible.value = false
  load()
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; align-items: center; margin-bottom: 14px; }
.spacer { flex: 1; }
.muted { color: #98a0ad; font-size: 12px; }
.danger-text { color: #c4432b; font-size: 12px; }
</style>
