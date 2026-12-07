<template>
  <div class="page-card">
    <div class="toolbar">
      <el-input v-model="q" placeholder="搜索昵称 / 手机号" clearable style="width:220px" @keyup.enter="page=1;load()" @clear="page=1;load()" />
      <el-select v-model="groupFilter" placeholder="分组" clearable style="width:140px" @change="page=1;load()">
        <el-option v-for="g in groups" :key="g" :label="g" :value="g" />
      </el-select>
      <el-button @click="resetFilter">重置</el-button>
      <div class="spacer"></div>
      <el-button type="primary" @click="inviteVisible = true">邀请学员</el-button>
      <div class="muted" style="margin-left:12px">共 {{ total }} 人（上限 50）</div>
    </div>

    <el-table :data="list" stripe>
      <el-table-column label="学员" min-width="180">
        <template #default="{ row }">
          <div style="display:flex;align-items:center;gap:10px">
            <span class="avatar-circle" :style="{ background: avColor(row.studentId) }">{{ avText(row.nickname) }}</span>
            <div>
              <div style="font-weight:600">{{ row.nickname }}</div>
              <div class="muted">ID: {{ row.studentId }}</div>
            </div>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="目标 · 水平" width="150">
        <template #default="{ row }">
          <el-tag size="small" type="primary" effect="light">{{ dict.goal[row.goal] || '—' }}</el-tag>
          <el-tag size="small" effect="plain" style="margin-left:4px">{{ dict.level[row.level] || '—' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="分组" width="110">
        <template #default="{ row }">
          <el-tag v-if="row.groupName" size="small" type="warning" effect="light">{{ row.groupName }}</el-tag>
          <span v-else class="muted">未分组</span>
        </template>
      </el-table-column>
      <el-table-column label="训练次数" width="90">
        <template #default="{ row }">{{ row.trainCount ?? 0 }}</template>
      </el-table-column>
      <el-table-column label="最近训练" width="160">
        <template #default="{ row }">{{ row.recentTrainTime || '—' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="200" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openProfile(row)">档案</el-button>
          <el-button link type="warning" size="small" @click="openGroup(row)">分组</el-button>
          <el-button link type="danger" size="small" @click="removeStudent(row)">移除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager-wrap">
      <el-pagination background layout="total, prev, pager, next" :total="total" :page-size="size" v-model:current-page="page" @current-change="load" />
    </div>

    <!-- 邀请弹窗 -->
    <el-dialog v-model="inviteVisible" title="邀请学员" width="460px">
      <el-form label-width="80px">
        <el-form-item label="手机号">
          <el-input v-model="invite.phone" placeholder="输入学员注册手机号" />
        </el-form-item>
        <div style="text-align:center;color:#909399;margin:6px 0">或</div>
        <el-form-item label="用户 ID">
          <el-input v-model="invite.studentId" placeholder="输入学员用户 ID" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="inviteVisible = false">取消</el-button>
        <el-button type="primary" @click="doInvite">发送邀请</el-button>
      </template>
    </el-dialog>

    <!-- 档案弹窗 -->
    <el-dialog v-model="profileVisible" :title="'学员档案 · ' + (profile.nickname || '')" width="560px">
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="用户 ID">{{ profile.studentId }}</el-descriptions-item>
        <el-descriptions-item label="手机号">{{ profile.phone }}</el-descriptions-item>
        <el-descriptions-item label="健身目标">{{ dict.goal[profile.goal] || '—' }}</el-descriptions-item>
        <el-descriptions-item label="训练水平">{{ dict.level[profile.level] || '—' }}</el-descriptions-item>
        <el-descriptions-item label="偏好部位">{{ profile.preferParts || '—' }}</el-descriptions-item>
        <el-descriptions-item label="伤病禁忌"><span style="color:#f56c6c">{{ profile.contraindication || '无' }}</span></el-descriptions-item>
        <el-descriptions-item label="训练次数">{{ profile.trainCount ?? 0 }} 次</el-descriptions-item>
        <el-descriptions-item label="累计时长">{{ profile.totalDuration ?? 0 }} 分钟</el-descriptions-item>
        <el-descriptions-item label="最近训练" :span="2">{{ profile.recentTrainTime || '—' }}</el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="profileVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 分组弹窗 -->
    <el-dialog v-model="groupVisible" title="设置学员分组" width="420px">
      <el-input v-model="groupName" placeholder="如：增肌组 / 减脂组" />
      <template #footer>
        <el-button @click="groupVisible = false">取消</el-button>
        <el-button type="primary" @click="saveGroup">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../../api/request'

const dict = {
  goal: { 1: '增肌', 2: '减脂', 3: '塑形', 4: '保持' },
  level: { 1: '新手', 2: '初级', 3: '进阶' }
}
const AVATAR_COLORS = ['#2f6bff', '#12b886', '#f76707', '#7950f2', '#e64980', '#1098ad', '#f59f00', '#5c940d']
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const q = ref('')
const groupFilter = ref(null)
const inviteVisible = ref(false)
const profileVisible = ref(false)
const groupVisible = ref(false)
const invite = ref({ phone: '', studentId: null })
const profile = ref({})
const groupName = ref('')
const currentGroupRow = ref(null)

const groups = computed(() => [...new Set(list.value.map(r => r.groupName).filter(Boolean))])

function avColor(id) { return AVATAR_COLORS[(id || 0) % AVATAR_COLORS.length] }
function avText(n) { return (n || '?').slice(0, 1) }

async function load() {
  const data = await request.get('/coach/student', {
    params: { keyword: q.value || undefined, group: groupFilter.value || undefined, page: page.value, pageSize: size.value }
  })
  list.value = data.list
  total.value = data.total
}

function resetFilter() { q.value = ''; groupFilter.value = null; page.value = 1; load() }

async function doInvite() {
  if (!invite.value.phone && !invite.value.studentId) { ElMessage.warning('请输入手机号或用户 ID'); return }
  await request.post('/coach/student/invite', {
    phone: invite.value.phone || undefined,
    studentId: invite.value.studentId ? Number(invite.value.studentId) : undefined
  })
  ElMessage.success('邀请已发送，等待学员确认')
  inviteVisible.value = false
  invite.value = { phone: '', studentId: null }
  load()
}

async function openProfile(row) {
  profile.value = await request.get(`/coach/student/${row.studentId}`)
  profileVisible.value = true
}

function openGroup(row) { currentGroupRow.value = row; groupName.value = row.groupName || ''; groupVisible.value = true }

async function saveGroup() {
  await request.put(`/coach/student/${currentGroupRow.value.studentId}/group`, { groupName: groupName.value })
  ElMessage.success('分组已更新')
  groupVisible.value = false
  load()
}

async function removeStudent(row) {
  await ElMessageBox.confirm(`确定移除学员「${row.nickname}」吗？移除后互动立即失效。`, '移除学员', { type: 'warning' })
  await request.delete(`/coach/student/${row.studentId}`)
  ElMessage.success('已移除学员')
  load()
}

onMounted(load)
</script>
