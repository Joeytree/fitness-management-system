<template>
  <div class="page-card">
    <el-tabs v-model="tab" @tab-change="onTabChange">
      <!-- 未分配学员：指派 -->
      <el-tab-pane label="未分配学员" name="unassigned">
        <div class="toolbar">
          <el-input v-model="uq" placeholder="搜索昵称 / 手机号" clearable style="width:220px" @keyup.enter="uPage=1;loadUnassigned()" @clear="uPage=1;loadUnassigned()" />
          <el-button @click="uPage=1;loadUnassigned()">查询</el-button>
          <div class="spacer"></div>
          <el-button type="primary" :disabled="!uSelection.length || !assignCoachId" @click="doAssign">
            指派给所选教练（{{ uSelection.length }} 人）
          </el-button>
          <el-select v-model="assignCoachId" placeholder="选择教练" style="width:220px;margin-left:12px">
            <el-option v-for="c in coaches" :key="c.coachId" :label="`${c.nickname}（已带 ${c.studentCount ?? 0}/${c.maxStudents ?? 50} 人）`" :value="c.coachId" :disabled="(c.studentCount ?? 0) >= (c.maxStudents ?? 50)" />
          </el-select>
        </div>
        <div class="muted" style="margin-bottom:8px">范围为最近 30 天有训练记录、且当前无教练绑定的活跃学员</div>
        <el-table :data="uList" stripe @selection-change="s => uSelection = s">
          <el-table-column type="selection" width="45" />
          <el-table-column label="学员" min-width="170">
            <template #default="{ row }">
              <div style="font-weight:600">{{ row.nickname }}</div>
              <div class="muted">ID: {{ row.userId }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="phone" label="手机号" width="140" />
          <el-table-column label="目标" width="100">
            <template #default="{ row }">{{ dict.goal[row.goal] || '—' }}</template>
          </el-table-column>
          <el-table-column label="水平" width="100">
            <template #default="{ row }">{{ dict.level[row.level] || '—' }}</template>
          </el-table-column>
          <el-table-column prop="lastTrain" label="最近训练" width="170">
            <template #default="{ row }">{{ row.lastTrain || '—' }}</template>
          </el-table-column>
        </el-table>
        <div class="pager-wrap">
          <el-pagination background layout="total, prev, pager, next" :total="uTotal" :page-size="uSize" v-model:current-page="uPage" @current-change="loadUnassigned" />
        </div>
      </el-tab-pane>

      <!-- 已分配学员：转移 -->
      <el-tab-pane label="已分配学员" name="assigned">
        <div class="toolbar">
          <el-select v-model="aCoachFilter" placeholder="按教练筛选" clearable style="width:200px">
            <el-option v-for="c in coachFilterOptions" :key="c.coachId" :label="c.coachName" :value="c.coachId" />
          </el-select>
          <div class="muted" style="margin-left:12px">共 {{ filteredAssigned.length }} 条绑定</div>
          <div class="spacer"></div>
          <el-select v-model="transferCoachId" placeholder="转移到教练" style="width:220px">
            <el-option v-for="c in coaches" :key="c.coachId" :label="`${c.nickname}（已带 ${c.studentCount ?? 0}/${c.maxStudents ?? 50} 人）`" :value="c.coachId" />
          </el-select>
          <el-button type="warning" :disabled="!aSelection.length || !transferCoachId" style="margin-left:12px" @click="doTransfer">
            转移所选（{{ aSelection.length }} 人）
          </el-button>
        </div>
        <el-table :data="filteredAssigned" stripe @selection-change="s => aSelection = s" max-height="560">
          <el-table-column type="selection" width="45" />
          <el-table-column label="学员" min-width="150">
            <template #default="{ row }">
              <div style="font-weight:600">{{ row.studentName }}</div>
              <div class="muted">ID: {{ row.studentId }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="coachName" label="当前教练" width="130" />
          <el-table-column prop="phone" label="手机号" width="140" />
          <el-table-column label="分组" width="110">
            <template #default="{ row }">
              <el-tag v-if="row.groupName" size="small" type="warning" effect="light">{{ row.groupName }}</el-tag>
              <span v-else class="muted">未分组</span>
            </template>
          </el-table-column>
          <el-table-column prop="bindTime" label="绑定时间" width="170" />
        </el-table>
      </el-tab-pane>
    </el-tabs>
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

const tab = ref('unassigned')

// 教练下拉（审核通过且接单中）
const coaches = ref([])
const loadCoaches = async () => {
  const d = await request.get('/admin/coach/profile', { params: { auditStatus: 1, acceptStatus: 1, page: 1, pageSize: 100 } })
  coaches.value = d.list || []
}

// 未分配
const uq = ref('')
const uPage = ref(1)
const uSize = 10
const uTotal = ref(0)
const uList = ref([])
const uSelection = ref([])
const assignCoachId = ref(null)
const loadUnassigned = async () => {
  const d = await request.get('/admin/coach/student/unassigned', { params: { keyword: uq.value || undefined, page: uPage.value, pageSize: uSize } })
  uList.value = d.list || []
  uTotal.value = d.total || 0
  uSelection.value = []
}

// 已分配
const aList = ref([])
const aSelection = ref([])
const aCoachFilter = ref(null)
const transferCoachId = ref(null)
const coachFilterOptions = computed(() => {
  const map = new Map()
  aList.value.forEach(r => map.set(r.coachId, { coachId: r.coachId, coachName: r.coachName }))
  return [...map.values()]
})
const filteredAssigned = computed(() =>
  aCoachFilter.value ? aList.value.filter(r => r.coachId === aCoachFilter.value) : aList.value
)
const loadAssigned = async () => {
  aList.value = await request.get('/admin/coach/student/assigned') || []
  aSelection.value = []
}

const doAssign = () => {
  ElMessageBox.prompt(`确认将 ${uSelection.value.length} 名学员指派给所选教练？指派后立即生效并通知学员。`, '指派确认', {
    inputPlaceholder: '备注（可选，学员可见）',
    confirmButtonText: '确认指派', cancelButtonText: '取消'
  }).then(async ({ value }) => {
    const d = await request.post('/admin/coach/student/assign', {
      coachId: assignCoachId.value,
      userIds: uSelection.value.map(r => r.userId),
      note: value || null
    })
    ElMessage.success(`指派完成，共 ${d.affected} 人`)
    loadUnassigned(); loadAssigned(); loadCoaches()
  }).catch(() => {})
}

const doTransfer = () => {
  ElMessageBox.confirm(`确认将 ${aSelection.value.length} 名学员转移到所选教练？原绑定将保留为历史记录。`, '转移确认', {
    confirmButtonText: '确认转移', cancelButtonText: '取消', type: 'warning'
  }).then(async () => {
    const d = await request.post('/admin/coach/student/transfer', {
      coachId: transferCoachId.value,
      userIds: aSelection.value.map(r => r.studentId)
    })
    ElMessage.success(`转移完成，共 ${d.affected} 人`)
    loadAssigned(); loadCoaches()
  }).catch(() => {})
}

const onTabChange = (t) => { if (t === 'assigned') loadAssigned() }

onMounted(() => {
  loadCoaches()
  loadUnassigned()
})
</script>

<style scoped>
.toolbar { display: flex; align-items: center; margin-bottom: 14px; flex-wrap: wrap; gap: 8px; }
.spacer { flex: 1; }
.muted { color: #909399; font-size: 13px; }
.pager-wrap { display: flex; justify-content: flex-end; margin-top: 14px; }
</style>
