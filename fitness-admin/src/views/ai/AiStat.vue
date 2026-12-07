<template>
  <div>
    <div class="stat-grid">
      <div class="stat-card">
        <div class="sc-label">累计问答</div>
        <div class="sc-value">{{ data.totalQa }}</div>
        <div class="sc-sub">今日 {{ data.todayQa }} 次</div>
      </div>
      <div class="stat-card">
        <div class="sc-label">知识命中率</div>
        <div class="sc-value">{{ data.hitRate }}%</div>
        <div class="sc-sub">直接命中条目，不调模型</div>
      </div>
      <div class="stat-card">
        <div class="sc-label">平均首响</div>
        <div class="sc-value">{{ data.avgLatencyMs }}<span class="unit">ms</span></div>
        <div class="sc-sub">回答段耗时</div>
      </div>
      <div class="stat-card">
        <div class="sc-label">满意度</div>
        <div class="sc-value">{{ data.satisfaction }}%</div>
        <div class="sc-sub">有用 {{ data.useful }} / 无用 {{ data.useless }}</div>
      </div>
      <div class="stat-card warn">
        <div class="sc-label">待处理</div>
        <div class="sc-value">{{ pendingTotal }}</div>
        <div class="sc-sub">反馈 {{ data.pendingFeedback }} · 未命中 {{ data.pendingUnknown }} · 工单 {{ data.pendingHandoff }}</div>
      </div>
      <div class="stat-card">
        <div class="sc-label">知识库</div>
        <div class="sc-value">{{ data.knowledge.qaPublished }}<span class="unit">条</span></div>
        <div class="sc-sub">切片 {{ data.knowledge.activeChunks }} · 文档 {{ data.knowledge.publishedDocs }}</div>
      </div>
    </div>

    <div class="charts">
      <div class="chart-box">
        <div class="chart-title">近 7 天问答量与命中量</div>
        <div ref="trendRef" class="chart"></div>
      </div>
      <div class="chart-box">
        <div class="chart-title">回答类型分布</div>
        <div ref="pieRef" class="chart"></div>
      </div>
    </div>

    <div class="page-card" style="margin-top:16px">
      <div class="chart-title" style="margin-bottom:10px">高频未命中问题（Top 5）</div>
      <el-table :data="data.topUnknown" size="small" stripe>
        <el-table-column prop="question" label="问题" min-width="320" />
        <el-table-column prop="askCount" label="被问次数" width="120" />
      </el-table>
      <el-empty v-if="!data.topUnknown.length" description="暂无未命中问题" :image-size="60" />
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, nextTick } from 'vue'
import * as echarts from 'echarts'
import request from '../../api/request'

const data = ref({
  totalQa: 0, todayQa: 0, hitRate: 0, avgLatencyMs: 0, satisfaction: 0,
  useful: 0, useless: 0, pendingFeedback: 0, pendingUnknown: 0, pendingHandoff: 0,
  knowledge: { qaPublished: 0, activeChunks: 0, publishedDocs: 0 },
  typeDistribution: [], trend: [], topUnknown: []
})
const trendRef = ref(null)
const pieRef = ref(null)
const pendingTotal = computed(() => (data.value.pendingFeedback || 0) + (data.value.pendingUnknown || 0) + (data.value.pendingHandoff || 0))

async function load() {
  data.value = await request.get('/admin/ai/stat/dashboard', { params: { days: 7 } })
  await nextTick()
  renderTrend()
  renderPie()
}

function renderTrend() {
  const chart = echarts.init(trendRef.value)
  const rows = data.value.trend || []
  chart.setOption({
    grid: { left: 40, right: 16, top: 20, bottom: 28 },
    tooltip: { trigger: 'axis' },
    legend: { right: 0, top: 0, itemWidth: 10, itemHeight: 10, textStyle: { fontSize: 11 } },
    xAxis: { type: 'category', data: rows.map(r => String(r.d).slice(5)), axisLine: { lineStyle: { color: '#e6ebf2' } }, axisLabel: { color: '#8b968f', fontSize: 11 } },
    yAxis: { type: 'value', splitLine: { lineStyle: { color: '#f1f4f8' } }, axisLabel: { color: '#8b968f', fontSize: 11 } },
    series: [
      { name: '问答量', type: 'line', smooth: true, symbolSize: 6, data: rows.map(r => r.total), areaStyle: { opacity: 0.12 }, itemStyle: { color: '#10b981' } },
      { name: '命中量', type: 'line', smooth: true, symbolSize: 6, data: rows.map(r => r.hit), itemStyle: { color: '#3c7bc4' } }
    ]
  })
  window.addEventListener('resize', () => chart.resize())
}

function renderPie() {
  const chart = echarts.init(pieRef.value)
  const rows = data.value.typeDistribution || []
  chart.setOption({
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, itemWidth: 10, itemHeight: 10, textStyle: { fontSize: 11 } },
    series: [{
      type: 'pie', radius: ['42%', '66%'], center: ['50%', '44%'],
      data: rows.map(r => ({ name: r.label, value: r.count })),
      label: { fontSize: 11, formatter: '{b}\n{d}%' }
    }]
  })
  window.addEventListener('resize', () => chart.resize())
}

onMounted(load)
</script>

<style scoped>
.stat-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 14px; }
.stat-card { background: #fff; border-radius: 14px; padding: 18px 20px; box-shadow: 0 2px 10px rgba(20, 40, 60, 0.04); }
.stat-card.warn { background: #fffaf2; }
.sc-label { font-size: 12px; color: #8b968f; }
.sc-value { font-size: 30px; font-weight: 800; margin-top: 6px; color: #1f2d3d; }
.unit { font-size: 14px; font-weight: 500; margin-left: 3px; color: #8b968f; }
.sc-sub { font-size: 11px; color: #9aa4ae; margin-top: 4px; }
.charts { display: grid; grid-template-columns: 1.4fr 1fr; gap: 14px; margin-top: 16px; }
.chart-box { background: #fff; border-radius: 14px; padding: 16px 18px; box-shadow: 0 2px 10px rgba(20, 40, 60, 0.04); }
.chart-title { font-size: 14px; font-weight: 700; color: #1f2d3d; }
.chart { height: 280px; margin-top: 8px; }
</style>
