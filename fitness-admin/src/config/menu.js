/**
 * 后台信息架构配置：业务域 → 分组 → 菜单项
 * 对照《超级管理员菜单栏改造书》第三、四节；权限码与原 Layout 保持一致，未新增。
 */

/** 顶部业务域（roles: 可见角色，'*' 表示登录即可见） */
export const DOMAINS = [
  { key: 'workbench', name: '工作台', desc: '今日待办与平台关键指标', icon: 'grid', home: '/workbench', coachHome: '/coach/workbench', roles: '*' },
  { key: 'content', name: '内容管理', desc: '用户与内容资产', icon: 'layers', home: '/user', roles: ['SUPER_ADMIN', 'EDITOR', 'CONTENT_MODERATOR'] },
  { key: 'ai', name: 'AI 智教', desc: '知识库与问答运营', icon: 'chip', home: '/ai/knowledge/qa', roles: ['SUPER_ADMIN', 'EDITOR'] },
  { key: 'coach', name: '教练业务', desc: '教练供给与带教执行', icon: 'medal', home: '/coach/manage', coachHome: '/coach/workbench', roles: ['SUPER_ADMIN', 'COACH'] }
]

/** 超管 / 运营视角 */
export const MENU_ADMIN = {
  workbench: [
    {
      items: [
        { label: '概览', icon: 'grid', path: '/workbench' },
        { label: '数据分析', icon: 'chart', path: '/dashboard' }
      ]
    }
  ],
  content: [
    {
      title: '用户与课程',
      items: [
        { label: '用户管理', icon: 'users', path: '/user', code: 'user' },
        { label: '课程管理', icon: 'play', path: '/course', code: 'course' },
        { label: '动作库', icon: 'dumbbell', path: '/action', code: 'action' },
        { label: '内容审核', icon: 'shieldCheck', path: '/review', code: 'review', badgeKey: 'pendingReview' }
      ]
    },
    {
      title: '内容资产',
      items: [
        { label: '食物库', icon: 'apple', path: '/food', code: 'food' },
        { label: '食谱推荐', icon: 'bowl', path: '/recipe', code: 'recipe' },
        { label: '资讯管理', icon: 'doc', path: '/article', code: 'article' }
      ]
    }
  ],
  ai: [
    {
      title: '知识库',
      items: [
        { label: '知识条目', icon: 'book', path: '/ai/knowledge/qa', code: 'ai:knowledge:qa' },
        { label: '知识文档', icon: 'doc', path: '/ai/knowledge/doc', code: 'ai:knowledge:doc' },
        { label: '知识分类', icon: 'folder', path: '/ai/knowledge/category', code: 'ai:knowledge:cat' },
        { label: '知识生命周期', icon: 'clock', path: '/ai/knowledge/lifecycle', code: 'ai:knowledge:review' }
      ]
    },
    {
      title: '问答运营',
      items: [
        { label: '问答审计', icon: 'search', path: '/ai/qa/log', code: 'ai:qa:view' },
        { label: '反馈处理', icon: 'chat', path: '/ai/qa/feedback', code: 'ai:qa:feedback', badgeKey: 'aiFeedback' },
        { label: '未命中问题', icon: 'help', path: '/ai/qa/unknown', code: 'ai:qa:feedback' },
        { label: '人工工单', icon: 'headset', path: '/ai/qa/handoff', code: 'ai:qa:handoff', badgeKey: 'aiHandoff' },
        { label: '评测集', icon: 'flask', path: '/ai/eval', code: 'ai:qa:eval' }
      ]
    },
    {
      title: '分析与配置',
      items: [
        { label: '数据看板', icon: 'bars', path: '/ai/stat', code: 'ai:stat' },
        { label: '课程治理', icon: 'dumbbell', path: '/ai/course', code: 'ai:course' },
        { label: '安全配置', icon: 'shield', path: '/ai/safety', code: 'ai:config:safety' },
        { label: '模型配置', icon: 'chip', path: '/ai/model', code: 'ai:model' }
      ]
    }
  ],
  coach: [
    {
      title: '教练供给',
      items: [
        { label: '教练管理', icon: 'medal', path: '/coach/manage', code: 'coach:manage' },
        { label: '教练档案', icon: 'card', path: '/coach/profile', code: 'coach:profile', badgeKey: 'coachApply' },
        { label: '学员分配', icon: 'compass', path: '/coach/assign', code: 'coach:assign:exec' },
        { label: '教练绩效', icon: 'trend', path: '/coach/performance', code: 'coach:perf:view' }
      ]
    }
  ]
}

/** 教练视角 */
export const MENU_COACH = {
  workbench: [
    { items: [{ label: '概览', icon: 'grid', path: '/coach/workbench' }] }
  ],
  coach: [
    {
      title: '我的带教',
      items: [
        { label: '工作台', icon: 'grid', path: '/coach/workbench' },
        { label: '学员管理', icon: 'users', path: '/coach/student', code: 'coach:student' },
        { label: '我的排期', icon: 'calendar', path: '/coach/schedule' },
        { label: '计划管理', icon: 'list', path: '/coach/plan', code: 'coach:plan' },
        { label: '训练监督', icon: 'monitor', path: '/coach/supervise', code: 'coach:supervise' },
        { label: '沟通反馈', icon: 'chat', path: '/coach/chat', code: 'coach:chat' }
      ]
    }
  ]
}

/** 右上角齿轮：系统管理 */
export const SYSTEM_MENU = [
  { label: '角色管理', icon: 'userCheck', path: '/system/role', code: 'system:role' },
  { label: '权限管理', icon: 'shield', path: '/system/permission', code: 'system:permission' },
  { label: '管理员管理', icon: 'shieldCheck', path: '/system/admin', code: 'system:admin' }
]

export function menuOf(isCoach) {
  return isCoach ? MENU_COACH : MENU_ADMIN
}

export function domainVisible(domain, role) {
  if (domain.roles === '*') return true
  if (!role) return false
  return domain.roles.includes(role)
}

/** 由当前路径反查所属业务域 */
export function domainOfPath(path, isCoach) {
  const menu = menuOf(isCoach)
  for (const d of DOMAINS) {
    const groups = menu[d.key]
    if (!groups) continue
    for (const g of groups) {
      for (const it of g.items) {
        if (path === it.path || path.startsWith(it.path + '/')) return d.key
      }
    }
  }
  return 'workbench'
}
