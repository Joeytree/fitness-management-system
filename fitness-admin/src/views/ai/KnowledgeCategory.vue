<template>
  <div class="page-card">
    <div class="toolbar">
      <div class="muted">分类来自知识条目的 category 字段；占比 = 已发布 / 总数。点击可跳转到该分类的条目列表。</div>
      <div class="spacer"></div>
      <el-button @click="load">刷新</el-button>
    </div>

    <el-table :data="rows" stripe v-loading="loading">
      <el-table-column prop="category" label="分类" min-width="180">
        <template #default="{ row }">
          <el-button link type="primary" @click="goQa(row.category)">{{ row.category }}</el-button>
        </template>
      </el-table-column>
      <el-table-column prop="total" label="条目总数" width="120" />
      <el-table-column prop="published" label="已发布" width="120" />
      <el-table-column label="发布占比" min-width="260">
        <template #default="{ row }">
          <el-progress :percentage="pct(row)" :stroke-width="10" :color="pct(row) >= 80 ? '#10b981' : '#f0a04b'" />
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import request from '../../api/request'

const router = useRouter()
const rows = ref([])
const loading = ref(false)

function pct(row) {
  if (!row.total) return 0
  return Math.round((row.published / row.total) * 100)
}

async function load() {
  loading.value = true
  try {
    rows.value = await request.get('/admin/ai/knowledge/categories')
  } finally {
    loading.value = false
  }
}

function goQa(category) {
  router.push({ path: '/ai/knowledge/qa', query: { category } })
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; align-items: center; margin-bottom: 14px; }
.spacer { flex: 1; }
</style>
