<template>
  <div class="page-card">
    <el-tabs v-model="tab">
      <!-- 教练账号 -->
      <el-tab-pane label="教练账号" name="account">
        <div class="toolbar">
          <div class="muted">教练登录 PC 管理端后进入教练工作台（学员/计划/监督/沟通四模块）。</div>
          <div class="spacer"></div>
          <el-button type="primary" @click="openForm()">+ 新增教练</el-button>
        </div>
        <el-table :data="coaches" stripe>
          <el-table-column label="登录账号" width="150">
            <template #default="{ row }"><span style="font-weight:600">{{ row.username }}</span></template>
          </el-table-column>
          <el-table-column prop="nickname" label="显示名" min-width="140" />
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status === 1 ? 'success' : 'danger'" effect="light">{{ row.status === 1 ? '正常' : '禁用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="创建时间" width="170">
            <template #default="{ row }">{{ row.createTime || '—' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="190" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openForm(row)">编辑</el-button>
              <el-popconfirm :title="row.status === 1 ? '禁用后该教练无法登录' : '确认恢复该教练？'" @confirm="toggle(row)">
                <template #reference>
                  <el-button link :type="row.status === 1 ? 'warning' : 'success'" size="small">{{ row.status === 1 ? '禁用' : '启用' }}</el-button>
                </template>
              </el-popconfirm>
              <el-popconfirm title="删除后不可恢复，确认删除该教练？" @confirm="remove(row)">
                <template #reference>
                  <el-button link type="danger" size="small">删除</el-button>
                </template>
              </el-popconfirm>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- 教练权限 -->
      <el-tab-pane label="教练权限" name="perm">
        <div class="toolbar">
          <div class="muted">配置「教练」角色的菜单权限（所有教练账号共享，配一次全部生效）。</div>
          <div class="spacer"></div>
          <el-button type="primary" @click="savePerm">保存权限</el-button>
        </div>
        <el-alert type="info" :closable="false" show-icon title="建议教练只保留「学员管理 / 计划管理 / 训练监督 / 沟通反馈」四项，勿勾选管理端菜单。" style="margin-bottom:12px" />
        <el-tree ref="permTree" :data="permTreeData" show-checkbox node-key="id" default-expand-all :props="{ label: 'name', children: 'children' }" />
      </el-tab-pane>
    </el-tabs>

    <!-- 教练账号编辑弹窗 -->
    <el-dialog v-model="formVisible" :title="form.id ? '编辑教练' : '新增教练'" width="440px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="登录账号" required><el-input v-model="form.username" :disabled="!!form.id" placeholder="如 coach_zhang" /></el-form-item>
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
const admins = ref([])
const roles = ref([])
const permissions = ref([])
const formVisible = ref(false)
const form = ref({})
const permTree = ref(null)
const permTreeData = ref([])

const coachRoleId = computed(() => {
  const r = roles.value.find(x => x.code === 'COACH')
  return r ? r.id : null
})
const coaches = computed(() => admins.value.filter(a => coachRoleId.value != null && a.roleId === coachRoleId.value))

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

async function load() {
  admins.value = await request.get('/admin/admin')
  roles.value = await request.get('/admin/role')
  permissions.value = await request.get('/admin/permission')
  permTreeData.value = buildTree(permissions.value)
  loadPerm()
}

async function loadPerm() {
  if (!coachRoleId.value) return
  const ids = await request.get(`/admin/role/${coachRoleId.value}/permission`)
  setTimeout(() => { permTree.value && permTree.value.setCheckedKeys(ids || []) }, 100)
}

function openForm(row) {
  form.value = row ? { ...row } : { username: '', nickname: '', password: '', roleId: coachRoleId.value }
  formVisible.value = true
}

async function saveForm() {
  if (!form.value.username) { ElMessage.warning('请填写登录账号'); return }
  if (form.value.id) {
    await request.put(`/admin/admin/${form.value.id}`, { nickname: form.value.nickname })
  } else {
    if (!form.value.password) { ElMessage.warning('请填写初始密码'); return }
    await request.post('/admin/admin', { username: form.value.username, password: form.value.password, nickname: form.value.nickname, roleId: coachRoleId.value })
  }
  ElMessage.success('保存成功')
  formVisible.value = false
  load()
}

async function toggle(row) {
  await request.put(`/admin/admin/${row.id}`, { status: row.status === 1 ? 0 : 1 })
  ElMessage.success(row.status === 1 ? '教练已禁用' : '教练已启用')
  load()
}

async function remove(row) {
  await request.delete(`/admin/admin/${row.id}`)
  ElMessage.success('教练已删除')
  load()
}

async function savePerm() {
  const checked = permTree.value.getCheckedKeys()
  const half = permTree.value.getHalfCheckedKeys()
  await request.put(`/admin/role/${coachRoleId.value}/permission`, { permissionIds: [...checked, ...half] })
  ElMessage.success('权限已保存（教练重新登录后按新权限生效）')
}

onMounted(load)
</script>
