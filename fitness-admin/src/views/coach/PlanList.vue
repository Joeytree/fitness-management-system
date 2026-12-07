<template>
  <div class="page-card">
    <el-tabs v-model="tab">
      <el-tab-pane label="计划模板库" name="template">
        <div class="toolbar">
          <el-button type="primary" @click="openTemplateEdit(null)">新建模板</el-button>
          <el-button type="success" @click="cycleVisible = true">生成周期计划</el-button>
          <div class="spacer"></div>
          <div class="muted">共 {{ templates.length }} 个模板</div>
        </div>
        <el-table :data="templates" stripe>
          <el-table-column prop="name" label="模板名称" min-width="180" />
          <el-table-column label="目标 · 水平" width="160">
            <template #default="{ row }">
              <el-tag size="small" type="primary" effect="light">{{ dict.goal[row.goal] || '—' }}</el-tag>
              <el-tag size="small" effect="plain" style="margin-left:4px">{{ dict.level[row.level] || '—' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="tags" label="标签" min-width="120">
            <template #default="{ row }">{{ row.tags || '—' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="220" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openAssign(row)">指派</el-button>
              <el-button link type="warning" size="small" @click="openTemplateEdit(row)">编辑</el-button>
              <el-button link type="danger" size="small" @click="deleteTemplate(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="已指派计划" name="assigned">
        <div class="toolbar">
          <el-select v-model="assignedStudent" placeholder="按学员筛选" clearable filterable style="width:200px" @change="loadAssigned">
            <el-option v-for="s in students" :key="s.studentId" :label="s.nickname" :value="s.studentId" />
          </el-select>
          <el-button @click="loadAssigned">刷新</el-button>
          <div class="spacer"></div>
          <div class="muted">共 {{ assigned.length }} 条计划</div>
        </div>
        <el-table :data="assigned" stripe>
          <el-table-column prop="name" label="计划名称" min-width="180" />
          <el-table-column prop="studentName" label="学员" width="120" />
          <el-table-column label="目标 · 水平" width="160">
            <template #default="{ row }">
              <el-tag size="small" type="primary" effect="light">{{ dict.goal[row.goal] || '—' }}</el-tag>
              <el-tag size="small" effect="plain" style="margin-left:4px">{{ dict.level[row.level] || '—' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="updateTime" label="更新时间" width="170">
            <template #default="{ row }">{{ row.updateTime || '—' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openAdjust(row)">调整</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <!-- 模板编辑弹窗 -->
    <el-dialog v-model="tplEditVisible" :title="tplForm.id ? '编辑模板' : '新建模板'" width="560px">
      <el-form label-width="80px">
        <el-form-item label="名称"><el-input v-model="tplForm.name" /></el-form-item>
        <el-form-item label="目标">
          <el-select v-model="tplForm.goal" style="width:100%">
            <el-option v-for="(v,k) in dict.goal" :key="k" :label="v" :value="Number(k)" />
          </el-select>
        </el-form-item>
        <el-form-item label="水平">
          <el-select v-model="tplForm.level" style="width:100%">
            <el-option v-for="(v,k) in dict.level" :key="k" :label="v" :value="Number(k)" />
          </el-select>
        </el-form-item>
        <el-form-item label="课程">
          <el-select v-model="tplForm.courseIds" multiple filterable placeholder="选择课程（按顺序排训练日）" style="width:100%">
            <el-option v-for="c in courses" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="tplEditVisible = false">取消</el-button>
        <el-button type="primary" @click="saveTemplate">保存</el-button>
      </template>
    </el-dialog>

    <!-- 指派弹窗 -->
    <el-dialog v-model="assignVisible" :title="'指派计划 · ' + (assignTpl.name || '')" width="500px">
      <el-form label-width="80px">
        <el-form-item label="选择学员">
          <el-select v-model="assignStudentIds" multiple filterable placeholder="选择绑定学员" style="width:100%">
            <el-option v-for="s in students" :key="s.studentId" :label="s.nickname + '（' + (s.groupName || '未分组') + '）'" :value="s.studentId" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button type="primary" @click="doAssign">指派</el-button>
      </template>
    </el-dialog>

    <!-- 调整弹窗 -->
    <el-dialog v-model="adjustVisible" :title="'调整计划 · ' + (adjustPlan.name || '')" width="560px">
      <el-form label-width="80px">
        <el-form-item label="名称"><el-input v-model="adjustPlan.name" /></el-form-item>
        <el-form-item label="课程">
          <el-select v-model="adjustPlan.courseIds" multiple filterable style="width:100%">
            <el-option v-for="c in courses" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="adjustVisible = false">取消</el-button>
        <el-button type="primary" @click="doAdjust">保存调整</el-button>
      </template>
    </el-dialog>

    <!-- 周期计划弹窗 -->
    <el-dialog v-model="cycleVisible" title="生成周期化学习计划" width="500px">
      <el-form label-width="80px">
        <el-form-item label="学员">
          <el-select v-model="cycle.studentId" filterable placeholder="选择绑定学员" style="width:100%">
            <el-option v-for="s in students" :key="s.studentId" :label="s.nickname" :value="s.studentId" />
          </el-select>
        </el-form-item>
        <el-form-item label="目标">
          <el-select v-model="cycle.goal" style="width:100%">
            <el-option v-for="(v,k) in dict.goal" :key="k" :label="v" :value="Number(k)" />
          </el-select>
        </el-form-item>
        <el-form-item label="水平">
          <el-select v-model="cycle.level" style="width:100%">
            <el-option v-for="(v,k) in dict.level" :key="k" :label="v" :value="Number(k)" />
          </el-select>
        </el-form-item>
        <el-form-item label="周数">
          <el-input-number v-model="cycle.weeks" :min="1" :max="12" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="cycleVisible = false">取消</el-button>
        <el-button type="primary" @click="doGenerate">AI 生成并指派</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../../api/request'

const dict = {
  goal: { 1: '增肌', 2: '减脂', 3: '塑形', 4: '保持' },
  level: { 1: '新手', 2: '初级', 3: '进阶' }
}
const tab = ref('template')
const templates = ref([])
const assigned = ref([])
const students = ref([])
const courses = ref([])
const assignedStudent = ref(null)

const tplEditVisible = ref(false)
const assignVisible = ref(false)
const adjustVisible = ref(false)
const cycleVisible = ref(false)
const tplForm = ref({ id: null, name: '', goal: 1, level: 1, courseIds: [] })
const assignTpl = ref({})
const assignStudentIds = ref([])
const adjustPlan = ref({})
const cycle = ref({ studentId: null, goal: 1, level: 1, weeks: 4 })

async function loadTemplates() { templates.value = await request.get('/coach/plan/template') }
async function loadAssigned() {
  assigned.value = await request.get('/coach/plan', { params: { studentId: assignedStudent.value || undefined } })
}
async function loadStudents() {
  const data = await request.get('/coach/student', { params: { page: 1, pageSize: 100 } })
  students.value = data.list
}
async function loadCourses() {
  const data = await request.get('/course', { params: { page: 1, pageSize: 200 } })
  courses.value = data.list
}

function courseIdsToItems(ids) { return ids.map((id, i) => ({ courseId: id, dayNo: i + 1 })) }

function openTemplateEdit(row) {
  tplForm.value = row
    ? { id: row.id, name: row.name, goal: row.goal, level: row.level, courseIds: [] }
    : { id: null, name: '', goal: 1, level: 1, courseIds: [] }
  tplEditVisible.value = true
}

async function saveTemplate() {
  const body = { name: tplForm.value.name, goal: tplForm.value.goal, level: tplForm.value.level, courses: courseIdsToItems(tplForm.value.courseIds) }
  if (tplForm.value.id) {
    await request.put(`/coach/plan/template/${tplForm.value.id}`, body)
  } else {
    await request.post('/coach/plan/template', body)
  }
  ElMessage.success('模板已保存')
  tplEditVisible.value = false
  loadTemplates()
}

async function deleteTemplate(row) {
  await ElMessageBox.confirm(`确定删除模板「${row.name}」吗？`, '删除模板', { type: 'warning' })
  await request.delete(`/coach/plan/template/${row.id}`)
  ElMessage.success('已删除')
  loadTemplates()
}

function openAssign(row) { assignTpl.value = row; assignStudentIds.value = []; assignVisible.value = true }

async function doAssign() {
  if (!assignStudentIds.value.length) { ElMessage.warning('请选择学员'); return }
  const res = await request.post('/coach/plan/assign', { templateId: assignTpl.value.id, studentIds: assignStudentIds.value })
  const fail = (res || []).filter(r => !r.success)
  ElMessage.success(`指派完成：成功 ${res.length - fail.length}，失败 ${fail.length}` + (fail.length ? '（' + fail.map(f => f.message).join('；') + '）' : ''))
  assignVisible.value = false
  loadAssigned()
}

function openAdjust(row) { adjustPlan.value = { ...row, courseIds: [] }; adjustVisible.value = true }

async function doAdjust() {
  await request.put(`/coach/plan/${adjustPlan.value.id}`, {
    name: adjustPlan.value.name, goal: adjustPlan.value.goal, level: adjustPlan.value.level,
    courses: courseIdsToItems(adjustPlan.value.courseIds)
  })
  ElMessage.success('计划已调整，学员端同步更新')
  adjustVisible.value = false
  loadAssigned()
}

async function doGenerate() {
  if (!cycle.value.studentId) { ElMessage.warning('请选择学员'); return }
  const data = await request.post('/coach/plan/generate', cycle.value)
  ElMessage.success(`已生成周期计划「${data.name}」，共 ${(data.days || []).length} 天`)
  cycleVisible.value = false
  loadAssigned()
}

onMounted(() => { loadTemplates(); loadAssigned(); loadStudents(); loadCourses() })
</script>
