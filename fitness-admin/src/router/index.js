import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('../views/Login.vue')
  },
  {
    path: '/',
    component: () => import('../layout/Layout.vue'),
    redirect: () => (localStorage.getItem('admin_role') === 'COACH' ? '/coach/workbench' : '/workbench'),
    children: [
      { path: 'workbench', name: 'Workbench', component: () => import('../views/workbench/Index.vue'), meta: { title: '工作台' } },
      { path: 'dashboard', name: 'Dashboard', component: () => import('../views/Dashboard.vue'), meta: { title: '数据分析' } },
      { path: 'user', name: 'UserList', component: () => import('../views/user/UserList.vue'), meta: { title: '用户管理' } },
      { path: 'course', name: 'CourseList', component: () => import('../views/course/CourseList.vue'), meta: { title: '课程管理' } },
      { path: 'course/edit', name: 'CourseEdit', component: () => import('../views/course/CourseEdit.vue'), meta: { title: '课程编辑' } },
      { path: 'action', name: 'ActionList', component: () => import('../views/action/ActionList.vue'), meta: { title: '动作管理' } },
      { path: 'action/edit', name: 'ActionEdit', component: () => import('../views/action/ActionEdit.vue'), meta: { title: '动作编辑' } },
      { path: 'review', name: 'ReviewList', component: () => import('../views/review/ReviewList.vue'), meta: { title: '内容审核' } },
      { path: 'food', name: 'FoodList', component: () => import('../views/food/FoodList.vue'), meta: { title: '食物库管理' } },
      { path: 'recipe', name: 'RecipeList', component: () => import('../views/recipe/RecipeList.vue'), meta: { title: '食谱管理' } },
      { path: 'article', name: 'ArticleList', component: () => import('../views/article/ArticleList.vue'), meta: { title: '资讯管理' } },
      { path: 'article/edit', name: 'ArticleEdit', component: () => import('../views/article/ArticleEdit.vue'), meta: { title: '文章编辑' } },
      { path: 'system/role', name: 'RoleList', component: () => import('../views/system/RoleList.vue'), meta: { title: '角色管理' } },
      { path: 'system/permission', name: 'PermissionList', component: () => import('../views/system/PermissionList.vue'), meta: { title: '权限管理' } },
      { path: 'system/admin', name: 'AdminList', component: () => import('../views/system/AdminList.vue'), meta: { title: '管理员管理' } },
      { path: 'ai/model', name: 'AiModelConfig', component: () => import('../views/ai/ModelConfig.vue'), meta: { title: '模型配置' } },
      { path: 'ai/safety', name: 'AiSafety', component: () => import('../views/ai/Safety.vue'), meta: { title: '安全配置' } },
      { path: 'ai/eval', name: 'AiEval', component: () => import('../views/ai/Eval.vue'), meta: { title: '评测集' } },
      { path: 'ai/knowledge/qa', name: 'AiKnowledgeQa', component: () => import('../views/ai/KnowledgeQa.vue'), meta: { title: '知识条目' } },
      { path: 'ai/knowledge/doc', name: 'AiKnowledgeDoc', component: () => import('../views/ai/KnowledgeDoc.vue'), meta: { title: '知识文档' } },
      { path: 'ai/knowledge/category', name: 'AiKnowledgeCategory', component: () => import('../views/ai/KnowledgeCategory.vue'), meta: { title: '知识分类' } },
      { path: 'ai/knowledge/lifecycle', name: 'AiKnowledgeLifecycle', component: () => import('../views/ai/Lifecycle.vue'), meta: { title: '知识生命周期' } },
      { path: 'ai/qa/log', name: 'AiQaLog', component: () => import('../views/ai/QaLog.vue'), meta: { title: '问答审计' } },
      { path: 'ai/qa/feedback', name: 'AiQaFeedback', component: () => import('../views/ai/QaFeedback.vue'), meta: { title: '反馈处理' } },
      { path: 'ai/qa/unknown', name: 'AiUnknownQuestion', component: () => import('../views/ai/UnknownQuestion.vue'), meta: { title: '未命中问题' } },
      { path: 'ai/qa/handoff', name: 'AiHandoff', component: () => import('../views/ai/HandoffList.vue'), meta: { title: '人工工单' } },
      { path: 'ai/stat', name: 'AiStat', component: () => import('../views/ai/AiStat.vue'), meta: { title: 'AI 数据看板' } },
      { path: 'ai/course', name: 'AiCourseGovern', component: () => import('../views/ai/AiCourseGovern.vue'), meta: { title: '课程治理' } },
      { path: 'coach/profile', name: 'CoachProfile', component: () => import('../views/coach/Profile.vue'), meta: { title: '教练档案' } },
      { path: 'coach/student', name: 'CoachStudent', component: () => import('../views/coach/StudentList.vue'), meta: { title: '学员管理' } },
      { path: 'coach/plan', name: 'CoachPlan', component: () => import('../views/coach/PlanList.vue'), meta: { title: '计划管理' } },
      { path: 'coach/supervise', name: 'CoachSupervise', component: () => import('../views/coach/Supervise.vue'), meta: { title: '训练监督' } },
      { path: 'coach/chat', name: 'CoachChat', component: () => import('../views/coach/Chat.vue'), meta: { title: '沟通反馈' } },
      { path: 'coach/manage', name: 'CoachManage', component: () => import('../views/coach/Manage.vue'), meta: { title: '教练管理' } },
      { path: 'coach/assign', name: 'CoachAssign', component: () => import('../views/coach/Assign.vue'), meta: { title: '学员分配' } },
      { path: 'coach/performance', name: 'CoachPerformance', component: () => import('../views/coach/Performance.vue'), meta: { title: '教练绩效' } },
      { path: 'coach/workbench', name: 'CoachWorkbench', component: () => import('../views/coach/Workbench.vue'), meta: { title: '教练工作台' } },
      { path: 'coach/schedule', name: 'CoachSchedule', component: () => import('../views/coach/Schedule.vue'), meta: { title: '我的排期' } }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to, from, next) => {
  const token = localStorage.getItem('admin_token')
  if (to.path === '/login') {
    next()
    return
  }
  if (!token) {
    next('/login')
    return
  }

  // 角色隔离：教练只进工作台；系统管理只对超管开放
  const role = localStorage.getItem('admin_role') || ''
  const isCoach = role === 'COACH'
  const coachArea = to.path.startsWith('/coach')
  const systemArea = to.path.startsWith('/system')
  // 以下路径虽在 /coach 下，但属超管页面
  const ADMIN_COACH_PATHS = ['/coach/profile', '/coach/assign', '/coach/manage', '/coach/performance']

  if (isCoach && (!coachArea || ADMIN_COACH_PATHS.includes(to.path))) {
    next('/coach/workbench')
    return
  }
  if (!isCoach && role && coachArea && !ADMIN_COACH_PATHS.includes(to.path)) {
    next('/dashboard')
    return
  }
  if (systemArea && role && role !== 'SUPER_ADMIN') {
    next('/dashboard')
    return
  }
  next()
})

export default router
