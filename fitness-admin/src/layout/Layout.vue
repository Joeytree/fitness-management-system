<template>
  <div class="admin-layout">
    <aside class="sidebar">
      <div class="side-brand">
        <div class="logo-icon">F</div>
        <b>健身管理后台</b>
      </div>
      <div class="side-menu">
        <template v-for="g in visibleMenus" :key="g.title">
          <div class="menu-group-title">{{ g.title }}</div>
          <div v-for="m in g.items" :key="m.path"
               class="menu-item" :class="{ active: isActive(m) }"
               @click="$router.push(m.path)">
            <span>{{ m.icon }}</span>
            <span style="flex:1">{{ m.label }}</span>
            <span v-if="m.badge && pendingCount > 0" class="badge">{{ pendingCount }}</span>
          </div>
        </template>
      </div>
    </aside>

    <div class="main-area">
      <div class="topbar">
        <div class="crumbs">
          <span>智慧健身系统</span>
          <span>/</span>
          <b>{{ currentTitle }}</b>
        </div>
        <div class="right">
          <div class="bell" v-if="!isCoach" @click="$router.push('/review')" title="待审核内容">
            <el-icon :size="18"><Bell /></el-icon>
            <span v-if="pendingCount > 0" class="dot">{{ pendingCount }}</span>
          </div>
          <el-dropdown trigger="click" @command="onCommand">
            <div class="user">
              <div class="avatar">{{ nickname.slice(0, 1) }}</div>
              <span>{{ nickname }}</span>
              <el-icon :size="12" style="color:#c0c4cc"><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </div>
      <div class="content">
        <router-view />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import request from '../api/request'
import { useAdminStore } from '../store/admin'

const route = useRoute()
const router = useRouter()
const store = useAdminStore()
const nickname = ref(localStorage.getItem('admin_nickname') || '管理员')
const isCoach = ref(false)

const pendingCount = computed(() => store.pendingCount)

const menuGroups = [
  {
    title: '总览',
    items: [{ label: '数据仪表盘', code: 'dashboard', path: '/dashboard', icon: '📊' }]
  },
  {
    title: '运营管理',
    items: [
      { label: '用户管理', code: 'user', path: '/user', icon: '👥' },
      { label: '课程管理', code: 'course', path: '/course', icon: '🏋️' },
      { label: '动作库', code: 'action', path: '/action', icon: '💪' },
      { label: '内容审核', code: 'review', path: '/review', icon: '✅', badge: true }
    ]
  },
  {
    title: '内容管理',
    items: [
      { label: '食物库', code: 'food', path: '/food', icon: '🥗' },
      { label: '食谱推荐', code: 'recipe', path: '/recipe', icon: '🍱' },
      { label: '资讯管理', code: 'article', path: '/article', icon: '📰' }
    ]
  },
  {
    title: 'AI 智教',
    items: [
      { label: '知识条目', code: 'ai:knowledge:qa', path: '/ai/knowledge/qa', icon: '📚' },
      { label: '知识文档', code: 'ai:knowledge:doc', path: '/ai/knowledge/doc', icon: '📄' },
      { label: '知识分类', code: 'ai:knowledge:cat', path: '/ai/knowledge/category', icon: '🗂️' },
      { label: '知识生命周期', code: 'ai:knowledge:review', path: '/ai/knowledge/lifecycle', icon: '⏰' },
      { label: '问答审计', code: 'ai:qa:view', path: '/ai/qa/log', icon: '🔍' },
      { label: '反馈处理', code: 'ai:qa:feedback', path: '/ai/qa/feedback', icon: '💬' },
      { label: '未命中问题', code: 'ai:qa:feedback', path: '/ai/qa/unknown', icon: '❓' },
      { label: '人工工单', code: 'ai:qa:handoff', path: '/ai/qa/handoff', icon: '🎧' },
      { label: '数据看板', code: 'ai:stat', path: '/ai/stat', icon: '📊' },
      { label: '课程治理', code: 'ai:course', path: '/ai/course', icon: '🏋️' },
      { label: '安全配置', code: 'ai:config:safety', path: '/ai/safety', icon: '🛡️' },
      { label: '评测集', code: 'ai:qa:eval', path: '/ai/eval', icon: '🧪' },
      { label: '模型配置', code: 'ai:model', path: '/ai/model', icon: '🧠' }
    ]
  },
  {
    title: '系统管理',
    items: [
      { label: '角色管理', code: 'system:role', path: '/system/role', icon: '👤' },
      { label: '权限管理', code: 'system:permission', path: '/system/permission', icon: '🔐' },
      { label: '管理员管理', code: 'system:admin', path: '/system/admin', icon: '🛡️' },
      { label: '教练管理', code: 'coach:manage', path: '/coach/manage', icon: '🏅' },
      { label: '教练档案', code: 'coach:profile', path: '/coach/profile', icon: '📇' },
      { label: '学员分配', code: 'coach:assign:exec', path: '/coach/assign', icon: '🧭' },
      { label: '教练绩效', code: 'coach:perf:view', path: '/coach/performance', icon: '📊' },
    ]
  },
  {
    title: '教练工作台',
    coachOnly: true,
    items: [
      { label: '工作台', path: '/coach/workbench', icon: '🏠' },
      { label: '学员管理', code: 'coach:student', path: '/coach/student', icon: '👥' },
      { label: '我的排期', path: '/coach/schedule', icon: '🗓️' },
      { label: '计划管理', code: 'coach:plan', path: '/coach/plan', icon: '📋' },
      { label: '训练监督', code: 'coach:supervise', path: '/coach/supervise', icon: '📈' },
      { label: '沟通反馈', code: 'coach:chat', path: '/coach/chat', icon: '💬' }
    ]
  }
]

const visibleMenus = computed(() => {
  return menuGroups
    .filter(g => !g.coachOnly || isCoach.value)
    .map(g => ({
      ...g,
      // 无 code 的菜单（教练工作台组）不做权限过滤，由 coachOnly 分组控制可见性
      items: g.items.filter(m => !m.code || store.hasAll || store.permissions.includes(m.code))
    }))
    .filter(g => g.items.length > 0)
})

const currentTitle = computed(() => {
  for (const g of menuGroups) {
    for (const m of g.items) {
      if (route.path === m.path) return m.label
      if (route.path.startsWith(m.path + '/')) return m.label + (route.path.includes('/edit') ? ' · 编辑' : '')
    }
  }
  return '数据仪表盘'
})

function isActive(m) {
  return route.path === m.path || route.path.startsWith(m.path + '/')
}

function onCommand(cmd) {
  if (cmd === 'logout') {
    localStorage.removeItem('admin_token')
    localStorage.removeItem('admin_nickname')
    store.setPermissions([])
    router.push('/login')
  }
}

async function loadAuth() {
  try {
    const me = await request.get('/admin/auth/me')
    store.setPermissions(me.permissions)
    nickname.value = me.admin.nickname || me.admin.username
    localStorage.setItem('admin_nickname', nickname.value)
    if (me.role && me.role.code === 'COACH') {
      isCoach.value = true
      return // 教练不加载管理员待审核计数，避免 401 被踢回登录
    }
  } catch (e) { /* 忽略 */ }
  try {
    const count = await request.get('/admin/review/count')
    store.setPendingCount(count.total || 0)
    store.setPendingDetail(count)
  } catch (e) { /* 忽略 */ }
}

onMounted(loadAuth)
</script>
