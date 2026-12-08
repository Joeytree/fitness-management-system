<template>
  <div class="wb">
    <!-- 欢迎区 -->
    <div class="wb-head">
      <div>
        <div class="wb-hi">{{ greeting }}，{{ nickname }}</div>
        <div class="wb-meta">
          {{ todayText }} · 今天有 <b>{{ todoTotal }}</b> 项待处理
          <template v-if="urgentCount > 0">，其中 {{ urgentCount }} 项建议今天给出结论</template>
        </div>
      </div>
      <div class="rt">
        <span class="muted">{{ updatedText }}</span>
        <button class="btn" :disabled="loading" @click="load">
          <Icon name="refresh" :size="14" /> 刷新
        </button>
      </div>
    </div>

    <div v-if="error" class="err-bar">
      <Icon name="alert" :size="15" />
      <span>工作台数据加载失败，指标已降级展示</span>
      <button class="btn sm" @click="load">重试</button>
    </div>

    <!-- 指标卡 -->
    <div class="kpis">
      <template v-if="loading && !data">
        <div v-for="i in 4" :key="i" class="kpi sk">
          <span class="sk-l" style="width:64px"></span>
          <span class="sk-n" style="width:88px"></span>
          <span class="sk-l" style="width:120px"></span>
        </div>
      </template>
      <template v-else>
        <button v-for="k in kpis" :key="k.lbl" class="kpi" @click="$router.push(k.to)">
          <span class="bar" :style="{ background: k.color }"></span>
          <span class="lbl">{{ k.lbl }}</span>
          <span class="num">{{ k.value }}<em v-if="k.unit">{{ k.unit }}</em></span>
          <span class="sub">{{ k.sub }}</span>
        </button>
      </template>
    </div>

    <!-- 待办中心 -->
    <div class="card">
      <div class="card-head">
        <div><h3>待办中心</h3><p>按业务域归类，点任一列进入对应列表</p></div>
        <span class="muted">共 {{ todoTotal }} 项</span>
      </div>
      <div class="todo-board">
        <div v-for="t in todos" :key="t.name" class="tb" @click="$router.push(t.to)">
          <div class="tb-h">
            <Icon :name="t.icon" :size="15" /> {{ t.name }}
            <em :class="{ zero: !t.total }">{{ t.total }}</em>
          </div>
          <div class="tb-big">{{ t.total }}</div>
          <div class="tb-list">
            <span v-for="r in t.rows" :key="r[0]">{{ r[0] }}<b>{{ r[1] }}</b></span>
          </div>
          <div class="tb-act">去处理 <Icon name="arrowRight" :size="12" /></div>
        </div>
      </div>
    </div>

    <!-- 快捷入口 + 趋势 -->
    <div class="split">
      <div class="card">
        <div class="card-head"><h3>快捷入口</h3><span class="muted">直达编辑页或筛选列表</span></div>
        <div class="quick-grid">
          <button v-for="q in quicks" :key="q.label" class="qk" :class="q.cls" @click="$router.push(q.to)">
            <span class="ic"><Icon :name="q.icon" :size="14" /></span>
            <span>{{ q.label }}</span>
          </button>
        </div>
      </div>

      <div class="card">
        <div class="card-head">
          <div><h3>近 7 日趋势</h3><p>AI 问答量（不含安全拦截与闲聊）与新增注册用户</p></div>
          <span class="muted">{{ trendHasData ? '单位：次 / 人' : '' }}</span>
        </div>
        <div v-if="loading && !data" class="chart-area">
          <div class="sk" style="height:178px;border-radius:8px"></div>
        </div>
        <div v-else-if="!trendHasData" class="chart-empty">
          <Icon name="chart" :size="22" />
          <p>近 7 日暂无问答与注册数据</p>
        </div>
        <div v-else ref="chartRef" class="chart-area"></div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, onBeforeUnmount, ref, watch } from 'vue'
import * as echarts from 'echarts'
import request from '../../api/request'
import { useAdminStore } from '../../store/admin'
import Icon from '../../components/Icon.vue'

const store = useAdminStore()
const data = ref(null)
const loading = ref(false)
const error = ref(false)
const chartRef = ref(null)
let chart = null

const nickname = computed(() => store.nickname || localStorage.getItem('admin_nickname') || '管理员')

const greeting = computed(() => {
  const h = new Date().getHours()
  if (h < 6) return '凌晨好'
  if (h < 11) return '早上好'
  if (h < 13) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
})

const todayText = computed(() => {
  const d = new Date()
  return `${d.getMonth() + 1} 月 ${d.getDate()} 日 周${'日一二三四五六'[d.getDay()]}`
})

const num = v => (v == null ? '—' : Number(v).toLocaleString('zh-CN'))
const sum = (...vals) => vals.reduce((n, v) => n + (Number(v) || 0), 0)

const todo = computed(() => data.value?.todo || {})
const todos = computed(() => {
  const list = []
  if (store.can('review')) {
    list.push({
      name: '内容审核',
      icon: 'shieldCheck',
      total: sum(todo.value.reviewCourse, todo.value.reviewMoment, todo.value.reviewAction),
      rows: [['课程待审', num(todo.value.reviewCourse)], ['动态待审', num(todo.value.reviewMoment)], ['动作待审', num(todo.value.reviewAction)]],
      to: '/review'
    })
  }
  if (store.can('ai:qa:feedback') || store.can('ai:qa:handoff')) {
    list.push({
      name: 'AI 待处理',
      icon: 'chat',
      total: sum(todo.value.aiFeedback, todo.value.aiHandoff),
      rows: [['用户反馈', num(todo.value.aiFeedback)], ['人工工单', num(todo.value.aiHandoff)]],
      to: '/ai/qa/feedback'
    })
  }
  if (store.can('coach:profile') || store.can('coach:manage')) {
    list.push({
      name: '教练事务',
      icon: 'medal',
      total: sum(todo.value.coachApply, todo.value.coachBooking),
      rows: [['入驻待审', num(todo.value.coachApply)], ['预约待确认', num(todo.value.coachBooking)]],
      to: '/coach/profile'
    })
  }
  return list
})

const todoTotal = computed(() => todos.value.reduce((n, t) => n + t.total, 0))
const urgentCount = computed(() => (todo.value.reviewCourse || 0) + (todo.value.aiFeedback || 0))

const kpis = computed(() => {
  const d = data.value || {}
  return [
    { lbl: '注册用户', value: num(d.userTotal), sub: '平台累计有效账号', color: '#2f6bff', to: '/user' },
    { lbl: '课程总数', value: num(d.courseTotal), sub: '不含 AI 与教练私有课', color: '#12b886', to: '/course' },
    { lbl: '待审核', value: num(d.pendingReview), sub: '课程 · 动态 · 动作', color: '#e8633a', to: '/review' },
    { lbl: 'AI 问答', value: num(d.aiQa7d), unit: '次 / 7日', sub: '不含安全拦截与闲聊', color: '#7950f2', to: '/ai/qa/log' }
  ]
})

const quicks = computed(() => {
  const list = [
    { icon: 'play', label: '新增课程', to: '/course/edit', cls: '', code: 'course' },
    { icon: 'book', label: '新增知识条目', to: '/ai/knowledge/qa', cls: 'g', code: 'ai:knowledge:qa' },
    { icon: 'medal', label: '审核教练', to: '/coach/profile', cls: 'o', code: 'coach:profile' },
    { icon: 'compass', label: '学员分配', to: '/coach/assign', cls: 'v', code: 'coach:assign:exec' },
    { icon: 'shieldCheck', label: '内容审核', to: '/review', cls: '', code: 'review' },
    { icon: 'chip', label: '模型配置', to: '/ai/model', cls: 'g', code: 'ai:model' }
  ]
  return list.filter(q => store.can(q.code))
})

const updatedText = computed(() => (data.value?.updatedAt ? `数据更新于 ${String(data.value.updatedAt).slice(11, 16)}` : ''))

function buildDays() {
  const days = []
  const now = new Date()
  for (let i = 6; i >= 0; i--) {
    const d = new Date(now)
    d.setDate(now.getDate() - i)
    days.push(`${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`)
  }
  return days
}

const trend = computed(() => {
  const days = buildDays()
  const fill = list => {
    const map = {}
    ;(list || []).forEach(r => {
      const key = String(r.d).slice(5)
      map[key] = Number(r.c) || 0
    })
    return days.map(d => map[d] || 0)
  }
  return {
    days,
    aiQa: fill(data.value?.trend?.aiQa),
    newUser: fill(data.value?.trend?.newUser)
  }
})

const trendHasData = computed(() =>
  trend.value.aiQa.some(v => v > 0) || trend.value.newUser.some(v => v > 0)
)

function renderChart() {
  if (!chartRef.value || !trendHasData.value) return
  if (chart) { chart.dispose(); chart = null }
  chart = echarts.init(chartRef.value)
  chart.setOption({
    grid: { left: 34, right: 14, top: 34, bottom: 26 },
    legend: {
      data: ['AI 问答', '新增用户'],
      right: 0, top: 0, icon: 'roundRect', itemWidth: 14, itemHeight: 3,
      textStyle: { fontSize: 11.5, color: '#8f97a6' }
    },
    tooltip: { trigger: 'axis', axisPointer: { type: 'line' } },
    xAxis: {
      type: 'category', boundaryGap: false, data: trend.value.days,
      axisLine: { lineStyle: { color: '#e4e8ef' } },
      axisTick: { show: false },
      axisLabel: { color: '#aab1bf', fontSize: 10.5 }
    },
    yAxis: {
      type: 'value', minInterval: 1,
      axisLabel: { color: '#aab1bf', fontSize: 10.5 },
      splitLine: { lineStyle: { color: '#f2f4f8' } }
    },
    series: [
      {
        name: 'AI 问答', type: 'line', smooth: true, symbolSize: 5,
        data: trend.value.aiQa, itemStyle: { color: '#2f6bff' },
        lineStyle: { width: 2, color: '#2f6bff' },
        areaStyle: { color: 'rgba(47,107,255,.08)' }
      },
      {
        name: '新增用户', type: 'line', smooth: true, symbolSize: 5,
        data: trend.value.newUser, itemStyle: { color: '#12b886' },
        lineStyle: { width: 2, color: '#12b886' },
        areaStyle: { color: 'rgba(18,184,134,.06)' }
      }
    ]
  })
}

async function load() {
  loading.value = true
  error.value = false
  try {
    const res = await request.get('/admin/workbench/overview')
    data.value = res
    store.setOverview(res)
  } catch (e) {
    error.value = true
    data.value = data.value || {}
  } finally {
    loading.value = false
    await nextTick()
    renderChart()
  }
}

const onResize = () => chart && chart.resize()

onMounted(() => {
  load()
  window.addEventListener('resize', onResize)
})
onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  if (chart) chart.dispose()
})
watch(trendHasData, async () => { await nextTick(); renderChart() })
</script>

<style scoped>
.wb { min-height: 100%; }
.wb-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 20px; margin-bottom: 16px; }
.wb-hi { font-size: 22px; font-weight: 600; letter-spacing: -.015em; line-height: 1.25; }
.wb-meta { margin-top: 7px; font-size: 12.5px; color: var(--ink-3); }
.wb-meta b { color: var(--warn); font-weight: 600; font-variant-numeric: tabular-nums; }
.wb-head .rt { display: flex; align-items: center; gap: 12px; flex: none; padding-top: 4px; }

.err-bar {
  display: flex; align-items: center; gap: 8px; margin-bottom: 14px;
  padding: 9px 14px; border-radius: 8px; font-size: 12.5px;
  background: var(--warn-soft); color: #a8431f; border: 1px solid #f3d3c6;
}
.err-bar .btn { margin-left: auto; }

.kpis { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 14px; }
.kpi {
  position: relative; background: #fff; border: 1px solid var(--line); border-radius: 10px;
  padding: 15px 16px 14px; text-align: left; cursor: pointer; overflow: hidden;
  transition: border-color .16s ease, box-shadow .16s ease, transform .16s ease;
  display: block; width: 100%; font-family: inherit;
}
.kpi:hover { border-color: #d3dcee; box-shadow: 0 6px 18px -10px rgba(31, 37, 51, .22); transform: translateY(-1px); }
.kpi .bar { position: absolute; top: 0; left: 0; right: 0; height: 2px; }
.kpi .lbl { font-size: 12px; color: var(--ink-3); display: block; }
.kpi .num {
  display: block; margin-top: 6px; font-size: 27px; font-weight: 700; letter-spacing: -.02em; line-height: 1.05;
  font-variant-numeric: tabular-nums; color: var(--ink);
}
.kpi .num em { font-size: 12px; font-weight: 500; font-style: normal; color: var(--ink-4); margin-left: 4px; letter-spacing: 0; }
.kpi .sub { display: block; margin-top: 7px; font-size: 11.5px; color: var(--ink-3); line-height: 1.4; }

.card { background: #fff; border: 1px solid var(--line); border-radius: 10px; }
.kpis + .card, .card + .split { margin-top: 14px; }
.card-head {
  display: flex; align-items: center; justify-content: space-between; gap: 14px;
  padding: 14px 18px; border-bottom: 1px solid var(--line);
}
.card-head h3 { margin: 0; font-size: 14px; font-weight: 600; letter-spacing: .01em; }
.card-head p { margin: 4px 0 0; font-size: 12px; color: var(--ink-3); line-height: 1.5; }

.todo-board { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); }
.tb {
  padding: 16px 20px 15px; border-right: 1px solid var(--line); cursor: pointer;
  transition: background .16s ease; position: relative;
}
.tb:last-child { border-right: 0; }
.tb:hover { background: var(--brand-soft-2); }
.tb-h { display: flex; align-items: center; gap: 7px; font-size: 12.5px; color: var(--ink-2); }
.tb-h :deep(svg) { color: var(--ink-3); }
.tb-h em {
  margin-left: auto; font-style: normal; font-size: 11.5px; font-weight: 600;
  background: var(--warn); color: #fff; border-radius: 9px; padding: 1px 7px; font-variant-numeric: tabular-nums;
}
.tb-h em.zero { background: #e7ebf2; color: var(--ink-3); }
.tb-big { font-size: 30px; font-weight: 700; line-height: 1.1; margin-top: 11px; letter-spacing: -.02em; font-variant-numeric: tabular-nums; }
.tb-list { margin-top: 10px; display: flex; flex-direction: column; gap: 5px; }
.tb-list span { display: flex; justify-content: space-between; font-size: 12px; color: var(--ink-3); }
.tb-list b { color: var(--ink); font-weight: 600; font-variant-numeric: tabular-nums; }
.tb-act { margin-top: 12px; display: inline-flex; align-items: center; gap: 4px; font-size: 12px; color: var(--brand); font-weight: 500; }
.tb:hover .tb-act { gap: 7px; }

.split { display: grid; grid-template-columns: minmax(0, .82fr) minmax(0, 1.18fr); gap: 14px; align-items: start; }
.quick-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; padding: 14px 16px 16px; }
.qk {
  display: flex; align-items: center; gap: 9px; padding: 10px 11px; border-radius: 7px;
  border: 1px solid var(--line); background: #fbfcfe; cursor: pointer; font-size: 12.5px; color: var(--ink-2);
  transition: all .15s ease; text-align: left; font-family: inherit;
}
.qk:hover { background: #fff; border-color: #cfdaea; color: var(--brand); box-shadow: 0 3px 10px -6px rgba(31, 37, 51, .2); }
.qk .ic {
  width: 26px; height: 26px; border-radius: 6px; flex: none; background: var(--brand-soft);
  color: var(--brand); display: flex; align-items: center; justify-content: center;
}
.qk.g .ic { background: var(--ok-soft); color: #0d9970; }
.qk.o .ic { background: var(--warn-soft); color: #cc4f27; }
.qk.v .ic { background: var(--violet-soft); color: #6244d6; }

.chart-area { padding: 8px 10px 6px; height: 214px; }
.chart-empty {
  height: 214px; display: flex; flex-direction: column; align-items: center; justify-content: center;
  gap: 8px; color: var(--ink-4); font-size: 12.5px;
}
.chart-empty p { margin: 0; }

/* 骨架屏 */
.sk { background: #fff; }
.sk-l, .sk-n, .sk-bar {
  display: block; border-radius: 4px;
  background: linear-gradient(90deg, #f2f4f8 25%, #e9edf5 37%, #f2f4f8 63%);
  background-size: 400% 100%; animation: sk 1.4s ease infinite;
}
.sk-l { height: 11px; margin-bottom: 9px; }
.sk-n { height: 24px; margin-bottom: 10px; }
@keyframes sk { 0% { background-position: 100% 50% } 100% { background-position: 0 50% } }

@media (max-width: 1240px) {
  .split { grid-template-columns: 1fr; }
}
</style>
