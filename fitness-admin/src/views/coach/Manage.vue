<template>
  <div class="page-card">
    <el-tabs v-model="tab">
      <!-- 教练账号 -->
      <el-tab-pane label="教练账号" name="account">
        <div class="toolbar">
          <el-input v-model="q.keyword" placeholder="教练姓名/账号" clearable style="width:200px"
                    @keyup.enter="search" />
          <el-button type="primary" style="margin-left:10px" @click="search">查询</el-button>
          <div class="spacer"></div>
          <span class="muted">账号与档案分离：新建账号后教练自行补档案，超管在「教练档案」审核</span>
          <el-button type="primary" style="margin-left:12px" @click="openForm()">+ 新增教练</el-button>
        </div>
        <el-table :data="coaches" stripe v-loading="loading">
          <el-table-column label="登录账号" width="160">
            <template #default="{ row }">
              <div style="font-weight:600">{{ row.username }}</div>
              <div class="muted">{{ row.nickname || '未设置显示名' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="擅长" min-width="150">
            <template #default="{ row }">
              <template v-if="row.specialties">
                <el-tag v-for="s in String(row.specialties).split(',')" :key="s" size="small" effect="light"
                        style="margin-right:4px">{{ s }}</el-tag>
              </template>
              <span v-else class="muted">档案未填写</span>
            </template>
          </el-table-column>
          <el-table-column label="带教" width="100">
            <template #default="{ row }">{{ row.studentCount || 0 }} / {{ row.maxStudents || 50 }}</template>
          </el-table-column>
          <el-table-column label="审核" width="100">
            <template #default="{ row }">
              <el-tag :type="['warning', 'success', 'danger'][row.auditStatus || 0]" size="small" effect="light">
                {{ ['待审核', '已通过', '已驳回'][row.auditStatus || 0] }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="接单" width="90">
            <template #default="{ row }">
              <el-tag :type="row.acceptStatus === 0 ? 'info' : 'success'" size="small" effect="light">
                {{ row.acceptStatus === 0 ? '已暂停' : '接单中' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="账号" width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="row.accountStatus === 1 ? 'success' : 'danger'" effect="plain">
                {{ row.accountStatus === 1 ? '正常' : '禁用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="创建时间" width="170">
            <template #default="{ row }">{{ row.createTime || '—' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="200" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openForm(row)">编辑</el-button>
              <el-popconfirm :title="row.accountStatus === 1 ? '禁用后该教练无法登录' : '确认恢复该教练？'"
                             @confirm="toggle(row)">
                <template #reference>
                  <el-button link :type="row.accountStatus === 1 ? 'warning' : 'success'" size="small">
                    {{ row.accountStatus === 1 ? '禁用' : '启用' }}
                  </el-button>
                </template>
              </el-popconfirm>
              <el-popconfirm title="删除前请确认无带教学员；删除后不可恢复" @confirm="remove(row)">
                <template #reference>
                  <el-button link type="danger" size="small">删除</el-button>
                </template>
              </el-popconfirm>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination background layout="total, prev, pager, next" :total="total" :page-size="q.pageSize"
                       :current-page="q.page" @current-change="p => { q.page = p; loadCoaches() }"
                       style="margin-top:14px;justify-content:flex-end" />
      </el-tab-pane>

      <!-- 教练权限 -->
      <el-tab-pane label="教练权限" name="perm">
        <div class="toolbar">
          <div class="muted">配置「教练」角色的菜单权限（所有教练账号共享，配一次全部生效）。</div>
          <div class="spacer"></div>
          <el-button type="primary" @click="savePerm">保存权限</el-button>
        </div>
        <el-alert type="info" :closable="false" show-icon
                  title="建议教练只保留「工作台 / 学员管理 / 我的排期 / 计划管理 / 训练监督 / 沟通反馈」，勿勾选管理端菜单。"
                  style="margin-bottom:12px" />
        <el-tree ref="permTree" :data="permTreeData" show-checkbox node-key="id" default-expand-all
                 :props="{ label: 'name', children: 'children' }" />
      </el-tab-pane>
    </el-tabs>

    <!-- 教练账号编辑弹窗 -->
    <el-dialog v-model="formVisible" :title="form.id ? '编辑教练' : '新增教练'" width="440px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="登录账号" required>
          <el-input v-model="form.username" :disabled="!!form.id" placeholder="如 coach_zhang" />
        </el-form-item>
        <el-form-item label="显示名"><el-input v-model="form.nickname" placeholder="如 王教练" /></el-form-item>
        <el-form-item v-if="!form.id" label="初始密码" required>
          <el-input v-model="form.password" type="password" show-password placeholder="教练登录密码" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" @click="saveForm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../../api/request'

const tab = ref('account')
const coaches = ref([])
const total = ref(0)
const loading = ref(false)
const roles = ref([])
const permissions = ref([])
const formVisible = ref(false)
const form = ref({})
const permTree = ref(null)
const permTreeData = ref([])
const q = ref({ keyword: '', page: 1, pageSize: 10 })

const coachRoleId = computed(() => {
  const r = roles.value.find(x => x.code === 'COACH')
  return r ? r.id : null
})

function buildTree(list) {
  const map = {}
  const roots = []
  list.forEach(p => { map[p.id] = { ...p, children: [] } })
  list.forEach(p => {
    if (p.parentId && map[p.parentId]) map[p.parentId].children.push(map[p.id])
    else roots.push(map[p.id])
  })
  return roots
}

async function loadCoaches() {
  loading.value = true
  try {
    const d = await request.get('/admin/coach/profile', {
      params: { keyword: q.value.keyword || undefined, page: q.value.page, pageSize: q.value.pageSize }
    })
    coaches.value = d.list || d.rows || []
    total.value = d.total || 0
  } finally {
    loading.value = false
  }
}

function search() { q.value.page = 1; loadCoaches() }

async function load() {
  roles.value = await request.get('/admin/role')
  permissions.value = await request.get('/admin/permission')
  permTreeData.value = buildTree(permissions.value)
  await Promise.all([loadCoaches(), loadPerm()])
}

async function loadPerm() {
  if (!coachRoleId.value) return
  const ids = await request.get(`/admin/role/${coachRoleId.value}/permission`)
  setTimeout(() => { permTree.value && permTree.value.setCheckedKeys(ids || []) }, 100)
}

function openForm(row) {
  form.value = row
    ? { id: row.coachId, username: row.username, nickname: row.nickname }
    : { username: '', nickname: '', password: '', roleId: coachRoleId.value }
  formVisible.value = true
}

async function saveForm() {
  if (!form.value.username) { ElMessage.warning('请填写登录账号'); return }
  if (form.value.id) {
    await request.put(`/admin/admin/${form.value.id}`, { nickname: form.value.nickname })
  } else {
    if (!form.value.password) { ElMessage.warning('请填写初始密码'); return }
    await request.post('/admin/admin', {
      username: form.value.username,
      password: form.value.password,
      nickname: form.value.nickname,
      roleId: coachRoleId.value
    })
  }
  ElMessage.success('保存成功')
  formVisible.value = false
  loadCoaches()
}

async function toggle(row) {
  await request.put(`/admin/admin/${row.coachId}`, { status: row.accountStatus === 1 ? 0 : 1 })
  ElMessage.success(row.accountStatus === 1 ? '教练已禁用' : '教练已启用')
  loadCoaches()
}

async function remove(row) {
  if (row.studentCount > 0) {
    ElMessage.warning(`该教练还有 ${row.studentCount} 名学员，请先在「学员分配」转移后再删除`)
    return
  }
  await request.delete(`/admin/admin/${row.coachId}`)
  ElMessage.success('教练已删除')
  loadCoaches()
}

async function savePerm() {
  const checked = permTree.value.getCheckedKeys()
  const half = permTree.value.getHalfCheckedKeys()
  await request.put(`/admin/role/${coachRoleId.value}/permission`, { permissionIds: [...checked, ...half] })
  ElMessage.success('权限已保存（教练重新登录后按新权限生效）')
}

onMounted(load)
</script>
