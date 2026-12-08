<template>
  <div class="app">
    <!-- 顶部：品牌 + 业务域 + 右侧操作 -->
    <header class="topbar">
      <div class="brand">
        <div class="logo">F</div>
        <div class="bt"><b>智慧健身</b><span>管理后台</span></div>
      </div>

      <nav class="domains">
        <button v-for="d in visibleDomains" :key="d.key" class="dm"
                :class="{ on: currentDomain === d.key }" @click="switchDomain(d)">
          {{ d.name }}
          <span v-if="d.key === 'content' && store.pendingCount > 0" class="dot"></span>
        </button>
      </nav>

      <div class="top-right">
        <button v-if="!store.isCoach" class="ico-btn" title="待审核内容" @click="$router.push('/review')">
          <Icon name="bell" :size="18" />
          <span v-if="store.pendingCount > 0" class="n">{{ store.pendingCount > 99 ? '99+' : store.pendingCount }}</span>
        </button>

        <el-dropdown v-if="systemMenus.length" trigger="click" @command="goPath">
          <button class="ico-btn" title="系统管理"><Icon name="gear" :size="18" /></button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item v-for="m in systemMenus" :key="m.path" :command="m.path">
                {{ m.label }}
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>

        <div class="vsep"></div>

        <el-dropdown trigger="click" @command="onCommand">
          <button class="user-btn">
            <span class="av">{{ avatarText }}</span>
            <span>{{ nickname }}</span>
            <Icon name="chevronDown" :size="12" />
          </button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item disabled>{{ roleName }}</el-dropdown-item>
              <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </header>

    <div class="shell">
      <!-- 左侧：当前域菜单 -->
      <aside class="sidebar">
        <div class="side-head">
          <div class="sn">{{ domainMeta.name }}</div>
          <div class="sd">{{ domainMeta.desc }}</div>
        </div>
        <nav class="side-nav">
          <template v-for="(g, gi) in groups" :key="gi">
            <div v-if="g.title" class="grp">{{ g.title }}</div>
            <a v-for="m in g.items" :key="m.path" class="mi" :class="{ on: isActive(m) }"
               @click="$router.push(m.path)">
              <Icon :name="m.icon" :size="17" />
              <span>{{ m.label }}</span>
              <span v-if="badgeOf(m)" class="pill">{{ badgeOf(m) }}</span>
            </a>
          </template>
        </nav>
        <div class="side-foot">
          <div>当前视角：<b>{{ roleName }}</b></div>
          <div style="margin-top:2px">可见 {{ visibleDomains.length }} 个业务域 · {{ featureCount }} 个功能</div>
        </div>
      </aside>

      <!-- 主内容 -->
      <main class="main">
        <div v-if="showPageHeader" class="ph">
          <div>
            <div class="bc">{{ domainMeta.name }} <span>/</span> <b>{{ currentLabel }}</b></div>
            <h1>{{ pageTitle }}</h1>
            <p>{{ pageDesc }}</p>
          </div>
        </div>
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import request from '../api/request'
import { useAdminStore } from '../store/admin'
import { DOMAINS, SYSTEM_MENU, domainOfPath, domainVisible, menuOf } from '../config/menu'
import Icon from '../components/Icon.vue'

const route = useRoute()
const router = useRouter()
const store = useAdminStore()

const nickname = ref(localStorage.getItem('admin_nickname') || '管理员')

const ROLE_NAMES = {
  SUPER_ADMIN: '系统管理员',
  EDITOR: '内容运营',
  CONTENT_MODERATOR: '内容审核员',
  COACH: '教练'
}
const roleName = computed(() => ROLE_NAMES[store.role] || '管理员')
const avatarText = computed(() => (nickname.value || '管').slice(0, 1))

/** 角色可见的顶部域 */
const visibleDomains = computed(() =>
  DOMAINS.filter(d => domainVisible(d, store.role))
)

/**
 * 当前业务域：默认由路径反查（深链/刷新可定位），
 * 教练的 /coach/workbench 同时属于「工作台」和「教练业务」，以用户点选的域为准。
 */
const pickedDomain = ref('')
watch(
  () => route.path,
  path => {
    if (store.isCoach && pickedDomain.value === 'coach' && path.startsWith('/coach/')) return
    pickedDomain.value = domainOfPath(path, store.isCoach)
  },
  { immediate: true }
)
const currentDomain = computed(() => {
  const key = pickedDomain.value || domainOfPath(route.path, store.isCoach)
  return visibleDomains.value.some(d => d.key === key) ? key : (visibleDomains.value[0]?.key || 'workbench')
})
const domainMeta = computed(() => DOMAINS.find(d => d.key === currentDomain.value) || DOMAINS[0])

/** 当前域左侧菜单：先取角色菜单，再按权限码过滤 */
const groups = computed(() => {
  const menu = menuOf(store.isCoach)
  const list = menu[currentDomain.value] || []
  return list
    .map(g => ({ ...g, items: g.items.filter(m => store.can(m.code)) }))
    .filter(g => g.items.length > 0)
})

/** 右上角系统管理：仅超管或拥有 system:* 权限 */
const systemMenus = computed(() => SYSTEM_MENU.filter(m => store.can(m.code)))

const featureCount = computed(() => {
  const menu = menuOf(store.isCoach)
  return DOMAINS.reduce((sum, d) => {
    if (!visibleDomains.value.some(v => v.key === d.key)) return sum
    const groupsOfDomain = menu[d.key] || []
    return sum + groupsOfDomain.reduce((n, g) => n + g.items.filter(m => store.can(m.code)).length, 0)
  }, 0)
})

const flatItems = computed(() => {
  const menu = menuOf(store.isCoach)
  return Object.values(menu).flat().flatMap(g => g.items)
})

const currentItem = computed(() =>
  flatItems.value.find(m => route.path === m.path || route.path.startsWith(m.path + '/'))
)

const currentLabel = computed(() => currentItem.value?.label || domainMeta.value.name)
const isEditPage = computed(() => route.path.endsWith('/edit'))
const pageTitle = computed(() => (isEditPage.value ? `${currentLabel.value} · 编辑` : currentLabel.value))

const DESC = {
  '/workbench': '今天该处理什么，一屏看完',
  '/dashboard': '注册增长、课程热度与打卡趋势，数据按自然日统计',
  '/user': '平台注册用户与画像数据，支持按状态与健身目标筛选',
  '/course': '课程上下架与编排，AI 与教练私有课不计入在架口径',
  '/action': '动作库维护，新增动作需审核通过后对小程序可见',
  '/review': '课程、动态、评论的待审内容集中处理，通过或驳回后即时生效',
  '/food': '食物库营养数据维护',
  '/recipe': '食谱推荐配置，关联食物库与热量口径',
  '/article': '资讯发布与上下架管理',
  '/coach/manage': '教练账号与角色权限，账号与档案分离管理',
  '/coach/profile': '教练档案与资质审核，通过后才进入教练市场',
  '/coach/assign': '未分配学员指派与跨教练转移，保留历史绑定',
  '/coach/performance': '带教、活跃、响应、满意度、履约五维客观指标',
  '/coach/workbench': '今日待办、风险学员与课程安排',
  '/coach/student': '名下学员列表、分组与训练历史',
  '/coach/schedule': '可约时段与预约状态处理',
  '/coach/plan': '模板计划、指派与周期计划生成',
  '/coach/supervise': '训练记录、打卡与完成率监督',
  '/coach/chat': '消息、训练反馈与动作点评',
  '/system/role': '角色与权限绑定，所有账号共享角色配置',
  '/system/permission': '权限树维护，菜单与按钮级权限码',
  '/system/admin': '管理员账号增删改查与状态管理'
}
const pageDesc = computed(() => DESC[route.path] || domainMeta.value.desc)

/** 工作台自带欢迎区，不再重复渲染页头 */
const showPageHeader = computed(() => !['/workbench', '/coach/workbench'].includes(route.path))

const isActive = m => route.path === m.path || route.path.startsWith(m.path + '/')

function badgeOf(m) {
  if (!m.badgeKey) return 0
  const o = store.overview
  if (!o) return 0
  const v = m.badgeKey === 'pendingReview' ? o.pendingReview : (o.todo || {})[m.badgeKey]
  return v > 0 ? v : 0
}

function switchDomain(d) {
  if (d.key === currentDomain.value) return
  pickedDomain.value = d.key
  const target = store.isCoach ? (d.coachHome || d.home) : d.home
  router.push(target)
}

const goPath = path => router.push(path)

function onCommand(cmd) {
  if (cmd !== 'logout') return
  localStorage.removeItem('admin_token')
  localStorage.removeItem('admin_nickname')
  localStorage.removeItem('admin_role')
  store.reset()
  router.push('/login')
}

async function loadAuth() {
  try {
    const me = await request.get('/admin/auth/me')
    store.setPermissions(me.permissions)
    store.setRole(me.role?.code || localStorage.getItem('admin_role') || '')
    nickname.value = me.admin.nickname || me.admin.username
    store.setNickname(nickname.value)
    localStorage.setItem('admin_nickname', nickname.value)
    if (me.role?.code) localStorage.setItem('admin_role', me.role.code)
  } catch (e) { /* 401 已由拦截器处理 */ }

  if (store.isCoach) return // 教练不拉管理端聚合，避免无权限 403

  try {
    const o = await request.get('/admin/workbench/overview', { silent: true })
    store.setOverview(o)
    store.setPendingCount(o?.pendingReview || 0)
  } catch (e) {
    // 聚合失败回退到原待审计数接口
    try {
      const count = await request.get('/admin/review/count', { silent: true })
      store.setPendingCount(count.total || 0)
      store.setPendingDetail(count)
    } catch (err) { /* 忽略 */ }
  }
}

onMounted(loadAuth)
</script>

<style scoped>
.app { display: flex; flex-direction: column; height: 100vh; overflow: hidden; }

/* ---------- 顶栏 ---------- */
.topbar { height: 60px; flex: none; background: var(--nav); color: #fff; display: flex; align-items: stretch; }
.brand { width: 248px; flex: none; display: flex; align-items: center; gap: 10px; padding: 0 18px; }
.brand .logo {
  width: 30px; height: 30px; border-radius: 8px; flex: none;
  background: linear-gradient(135deg, #4d8bff, #2f6bff);
  display: flex; align-items: center; justify-content: center;
  font-size: 15px; font-weight: 700; box-shadow: 0 4px 10px rgba(47, 107, 255, .35);
}
.brand .bt { display: flex; flex-direction: column; line-height: 1.25; min-width: 0; }
.brand .bt b { font-size: 14px; font-weight: 600; letter-spacing: .02em; white-space: nowrap; }
.brand .bt span { font-size: 11px; color: var(--nav-dim); letter-spacing: .04em; }

.domains { display: flex; align-items: stretch; flex: 1; min-width: 0; padding-left: 6px; }
.dm {
  position: relative; display: flex; align-items: center; gap: 7px;
  padding: 0 18px; color: var(--nav-text); cursor: pointer; font-size: 13.5px;
  border: 0; background: none; font-family: inherit; letter-spacing: .01em;
  transition: color .16s ease, background .16s ease;
}
.dm:hover { color: #fff; background: rgba(255, 255, 255, .045); }
.dm .dot {
  width: 5px; height: 5px; border-radius: 50%; background: var(--warn); flex: none;
  box-shadow: 0 0 0 3px rgba(232, 99, 58, .16);
}
.dm.on { color: #fff; font-weight: 600; }
.dm.on::after {
  content: ""; position: absolute; left: 14px; right: 14px; bottom: 0; height: 2px;
  background: var(--brand); border-radius: 2px 2px 0 0;
}

.top-right { display: flex; align-items: center; gap: 2px; padding-right: 14px; flex: none; }
.ico-btn {
  width: 34px; height: 34px; border-radius: 7px; border: 0; background: none; cursor: pointer;
  color: rgba(255, 255, 255, .72); display: flex; align-items: center; justify-content: center;
  position: relative; transition: background .16s ease, color .16s ease;
}
.ico-btn:hover { background: rgba(255, 255, 255, .09); color: #fff; }
.ico-btn .n {
  position: absolute; top: 4px; right: 3px; min-width: 16px; height: 16px; padding: 0 4px;
  border-radius: 8px; background: var(--warn); color: #fff; font-size: 10px; font-weight: 600;
  display: flex; align-items: center; justify-content: center; box-shadow: 0 0 0 2px var(--nav);
}
.vsep { width: 1px; height: 18px; background: var(--nav-line); margin: 0 8px; }

.user-btn {
  display: flex; align-items: center; gap: 8px; height: 34px; padding: 0 8px; border: 0; background: none;
  border-radius: 7px; color: rgba(255, 255, 255, .9); cursor: pointer; font-size: 13px; font-family: inherit;
  transition: background .16s ease;
}
.user-btn:hover { background: rgba(255, 255, 255, .09); }
.user-btn .av {
  width: 26px; height: 26px; border-radius: 50%; flex: none;
  background: linear-gradient(135deg, #4d8bff, #2f6bff); color: #fff;
  display: flex; align-items: center; justify-content: center; font-size: 11.5px; font-weight: 600;
}

/* ---------- 侧栏 ---------- */
.shell { flex: 1; display: flex; min-height: 0; }
.sidebar {
  width: 248px; flex: none; background: var(--nav-deep);
  display: flex; flex-direction: column; min-height: 0;
  border-right: 1px solid rgba(0, 0, 0, .28);
}
.side-head { padding: 16px 18px 14px; flex: none; border-bottom: 1px solid var(--nav-line); }
.side-head .sn { font-size: 14px; font-weight: 600; color: #fff; letter-spacing: .01em; }
.side-head .sd { font-size: 11px; color: var(--nav-dim); margin-top: 5px; line-height: 1.5; }
.side-nav { flex: 1; overflow-y: auto; padding: 8px 10px 18px; }
.side-nav::-webkit-scrollbar { width: 5px; }
.side-nav::-webkit-scrollbar-thumb { background: rgba(255, 255, 255, .13); border-radius: 3px; }
.side-nav::-webkit-scrollbar-thumb:hover { background: rgba(255, 255, 255, .22); }

.grp {
  padding: 14px 10px 6px; font-size: 11px; color: var(--nav-dim); letter-spacing: .06em;
  display: flex; align-items: center; gap: 7px;
}
.grp::before { content: ""; width: 9px; height: 1px; background: rgba(255, 255, 255, .2); flex: none; }
.grp:first-child { padding-top: 8px; }

.mi {
  display: flex; align-items: center; gap: 10px; height: 38px; padding: 0 11px; margin-bottom: 2px;
  border-radius: 6px; color: var(--nav-text); cursor: pointer; font-size: 13px;
  position: relative; transition: background .14s ease, color .14s ease;
}
.mi:hover { background: rgba(255, 255, 255, .055); color: #fff; }
.mi span { flex: 1; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.mi .pill {
  flex: none; min-width: 18px; height: 18px; padding: 0 5px; border-radius: 9px;
  background: var(--warn); color: #fff; font-size: 10.5px; font-weight: 600;
  display: flex; align-items: center; justify-content: center;
}
.mi.on { background: rgba(47, 107, 255, .15); color: #fff; font-weight: 500; }
.mi.on::before {
  content: ""; position: absolute; left: 0; top: 9px; bottom: 9px; width: 2px;
  background: #5b8bff; border-radius: 0 2px 2px 0;
}
.side-foot {
  flex: none; padding: 12px 18px; border-top: 1px solid var(--nav-line);
  font-size: 11px; color: var(--nav-dim); line-height: 1.6;
}
.side-foot b { color: rgba(255, 255, 255, .5); font-weight: 500; }

/* ---------- 主内容 ---------- */
.main { flex: 1; min-width: 0; overflow-y: auto; padding: 20px 24px 40px; }
.main::-webkit-scrollbar { width: 9px; }
.main::-webkit-scrollbar-thumb { background: #d6dbe6; border-radius: 5px; border: 2px solid var(--bg); }

.ph { display: flex; align-items: flex-start; justify-content: space-between; gap: 20px; margin-bottom: 16px; }
.ph .bc { font-size: 12px; color: var(--ink-4); margin-bottom: 7px; }
.ph .bc b { color: var(--ink-2); font-weight: 500; }
.ph h1 { margin: 0; font-size: 20px; font-weight: 600; letter-spacing: -.01em; line-height: 1.3; }
.ph p { margin: 7px 0 0; font-size: 12.5px; color: var(--ink-3); line-height: 1.6; max-width: 640px; }
</style>
