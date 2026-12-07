<template>
  <div class="page-card">
    <div class="toolbar">
      <span style="font-weight:600">选择学员：</span>
      <el-select v-model="studentId" filterable placeholder="选择绑定学员" style="width:220px" @change="loadAll">
        <el-option v-for="s in students" :key="s.studentId" :label="s.nickname" :value="s.studentId" />
      </el-select>
      <div class="spacer"></div>
      <el-button @click="loadAll">刷新</el-button>
    </div>

    <template v-if="studentId">
      <!-- 监督概览卡片 -->
      <div class="stat-row">
        <div class="stat-card">
          <div class="stat-num">{{ checkin.streak ?? 0 }}</div>
          <div class="stat-label">连续打卡（天）</div>
        </div>
        <div class="stat-card">
          <div class="stat-num">{{ checkin.total ?? 0 }}</div>
          <div class="stat-label">累计打卡（天）</div>
        </div>
        <div class="stat-card">
          <div class="stat-num">{{ records.length }}</div>
          <div class="stat-label">训练记录（条）</div>
        </div>
        <div class="stat-card">
          <div class="stat-num">{{ completeRate }}%</div>
          <div class="stat-label">计划完成率</div>
        </div>
      </div>

      <el-divider content-position="left">训练记录</el-divider>
      <el-table :data="records" stripe>
        <el-table-column prop="id" label="记录 ID" width="90" />
        <el-table-column prop="startTime" label="开始时间" width="180" />
        <el-table-column label="时长" width="90">
          <template #default="{ row }">{{ row.duration ?? 0 }} 分钟</template>
        </el-table-column>
        <el-table-column label="消耗" width="90">
          <template #default="{ row }">{{ row.calorie ?? 0 }} 千卡</template>
        </el-table-column>
        <el-table-column label="完成动作" width="100">
          <template #default="{ row }">{{ row.completedCount ?? 0 }} 个</template>
        </el-table-column>
        <el-table-column label="自评难度" width="110">
          <template #default="{ row }">{{ diffText(row.feedback) }}</template>
        </el-table-column>
      </el-table>

      <el-divider content-position="left">计划完成率</el-divider>
      <div class="toolbar">
        <el-select v-model="planId" placeholder="选择计划（不选则按全部训练）" clearable filterable style="width:280px" @change="loadComplete">
          <el-option v-for="p in plans" :key="p.id" :label="p.name" :value="p.id" />
        </el-select>
        <div class="spacer"></div>
        <span class="muted">完成 {{ complete.done }} / 应训 {{ complete.should }} · 完成率 {{ complete.rate }}%</span>
      </div>
    </template>
    <el-empty v-else description="请选择一名学员查看训练监督数据" />
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import request from '../../api/request'

const students = ref([])
const studentId = ref(null)
const records = ref([])
const checkin = ref({})
const plans = ref([])
const planId = ref(null)
const complete = ref({ done: 0, should: 0, rate: 0 })

const completeRate = computed(() => complete.value.rate)

function diffText(f) { return { 1: '太简单', 2: '适中', 3: '太难' }[f] || '—' }

async function loadStudents() {
  const data = await request.get('/coach/student', { params: { page: 1, pageSize: 100 } })
  students.value = data.list
}

async function loadAll() {
  if (!studentId.value) return
  records.value = await request.get('/coach/supervise/record', { params: { studentId: studentId.value } })
  checkin.value = await request.get('/coach/supervise/checkin', { params: { studentId: studentId.value } })
  plans.value = await request.get('/coach/plan', { params: { studentId: studentId.value } })
  planId.value = null
  loadComplete()
}

async function loadComplete() {
  if (!studentId.value) return
  complete.value = await request.get('/coach/supervise/complete', { params: { studentId: studentId.value, planId: planId.value || undefined } })
}

onMounted(loadStudents)
</script>

<style scoped>
.stat-row { display: flex; gap: 16px; margin-bottom: 16px }
.stat-card { flex: 1; background: #fff; border: 1px solid #ebeef5; border-radius: 8px; padding: 16px; text-align: center }
.stat-num { font-size: 26px; font-weight: 700; color: #10b981 }
.stat-label { font-size: 12px; color: #909399; margin-top: 4px }
</style>
