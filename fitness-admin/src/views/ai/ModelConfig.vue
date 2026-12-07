<template>
  <div class="page-card">
    <div class="toolbar">
      <div class="muted">
        在这里维护 AI 服务的接入参数：Key 加密存储、只显示脱敏值；同一时间只有一个「默认模型」参与生成，其余可保留备用。
      </div>
      <div class="spacer"></div>
      <el-button type="primary" @click="openForm()">+ 新增模型</el-button>
    </div>

    <el-table :data="rows" stripe v-loading="loading">
      <el-table-column label="配置名称" min-width="150">
        <template #default="{ row }">
          <span style="font-weight:600">{{ row.name }}</span>
          <el-tag v-if="row.isDefault === 1" size="small" type="success" effect="light" style="margin-left:6px">默认</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="供应商" width="150">
        <template #default="{ row }">{{ providerLabel(row.provider) }}</template>
      </el-table-column>
      <el-table-column label="模型" min-width="160">
        <template #default="{ row }"><code class="code">{{ row.model }}</code></template>
      </el-table-column>
      <el-table-column label="接口地址" min-width="220" show-overflow-tooltip>
        <template #default="{ row }"><span class="muted">{{ row.baseUrl }}</span></template>
      </el-table-column>
      <el-table-column label="API Key" width="150">
        <template #default="{ row }"><code class="code">{{ row.apiKeyMask || '—' }}</code></template>
      </el-table-column>
      <el-table-column label="连通性" width="150">
        <template #default="{ row }">
          <el-tag v-if="row.lastTestOk === 1" size="small" type="success" effect="light">正常</el-tag>
          <el-tag v-else-if="row.lastTestOk === 0" size="small" type="danger" effect="light">失败</el-tag>
          <span v-else class="muted">未测试</span>
          <div v-if="row.lastTestMsg && row.lastTestOk === 0" class="err-tip">{{ row.lastTestMsg }}</div>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-switch :model-value="row.status === 1" @change="toggle(row)" />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" :loading="testingId === row.id" @click="testSaved(row)">测试</el-button>
          <el-button link type="primary" size="small" :disabled="row.isDefault === 1" @click="setDefault(row)">设默认</el-button>
          <el-button link type="primary" size="small" @click="openForm(row)">编辑</el-button>
          <el-button link type="danger" size="small" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="formVisible" :title="form.id ? '编辑模型配置' : '新增模型配置'" width="620px">
      <el-form :model="form" label-width="104px">
        <el-form-item label="供应商">
          <el-select v-model="form.provider" style="width:100%" @change="applyPreset">
            <el-option v-for="p in presets" :key="p.code" :label="p.label" :value="p.code" />
          </el-select>
        </el-form-item>
        <el-form-item label="配置名称" required>
          <el-input v-model="form.name" placeholder="如：主用 DeepSeek" />
        </el-form-item>
        <el-form-item label="接口地址" required>
          <el-input v-model="form.baseUrl" placeholder="https://api.deepseek.com/v1" />
        </el-form-item>
        <el-form-item label="模型名" required>
          <el-select v-model="form.model" filterable allow-create default-first-option style="width:100%"
                     :placeholder="presetHint">
            <el-option v-for="m in modelOptions" :key="m" :label="m" :value="m" />
          </el-select>
        </el-form-item>
        <el-form-item label="API Key" :required="!form.id">
          <el-input v-model="form.apiKey" type="password" show-password
                    :placeholder="form.id ? '留空表示不修改（当前：' + (form.apiKeyMask || '已保存') + '）' : '粘贴服务商后台的 Key'" />
          <div class="hint">{{ keyHint }}</div>
        </el-form-item>
        <el-form-item label="温度 / 上限">
          <el-input-number v-model="form.temperature" :min="0" :max="2" :step="0.1" controls-position="right" style="width:130px" />
          <span style="margin:0 10px" class="muted">max_tokens</span>
          <el-input-number v-model="form.maxTokens" :min="16" :max="8192" :step="100" controls-position="right" style="width:140px" />
        </el-form-item>
        <el-form-item label="附加请求头">
          <el-input v-model="form.extraHeaders" type="textarea" :rows="2"
                    placeholder='可选，JSON。如豆包需要 {"X-...":"..."}' />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" placeholder="可选，记录用途或额度" />
        </el-form-item>
        <el-alert v-if="testResult" :type="testResult.ok ? 'success' : 'error'" :closable="false" show-icon
                  :title="(testResult.ok ? '连接成功' : '连接失败') + '（' + testResult.latencyMs + 'ms）'"
                  :description="testResult.ok ? '' : testResult.message" />
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button :loading="draftTesting" @click="testDraft">测试连接</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../../api/request'

const rows = ref([])
const presets = ref([])
const loading = ref(false)
const formVisible = ref(false)
const draftTesting = ref(false)
const testingId = ref(null)
const testResult = ref(null)
const form = ref(emptyForm())

function emptyForm() {
  return {
    id: null, name: '', provider: 'deepseek', baseUrl: '', model: '',
    apiKey: '', apiKeyMask: '', temperature: 0.1, maxTokens: 800,
    extraHeaders: '', remark: '', status: 1
  }
}

const currentPreset = computed(() => presets.value.find(p => p.code === form.value.provider) || null)
const modelOptions = computed(() => currentPreset.value?.models || [])
const presetHint = computed(() => currentPreset.value?.keyHint || '填写服务商文档中的模型名')
const keyHint = computed(() => currentPreset.value?.keyHint || '')

async function load() {
  loading.value = true
  try {
    rows.value = await request.get('/admin/ai/model')
  } finally {
    loading.value = false
  }
}

function providerLabel(code) {
  return presets.value.find(p => p.code === code)?.label || code
}

function openForm(row) {
  testResult.value = null
  if (row) {
    form.value = {
      ...emptyForm(), ...row,
      apiKey: '',
      temperature: Number(row.temperature ?? 0.1),
      maxTokens: Number(row.maxTokens ?? 800)
    }
  } else {
    form.value = emptyForm()
    applyPreset('deepseek')
  }
  formVisible.value = true
}

function applyPreset(code) {
  const p = presets.value.find(x => x.code === code)
  if (!p) return
  if (!form.value.id) {
    form.value.baseUrl = p.baseUrl
    form.value.model = p.models[0] || ''
    if (!form.value.name || form.value.name.startsWith('主用')) {
      form.value.name = '主用 ' + p.label.split('（')[0]
    }
  }
}

async function testDraft() {
  if (!form.value.apiKey) return ElMessage.warning('请先填写 API Key 再测试')
  draftTesting.value = true
  try {
    testResult.value = await request.post('/admin/ai/model/test', {
      baseUrl: form.value.baseUrl, model: form.value.model, apiKey: form.value.apiKey,
      extraHeaders: form.value.extraHeaders, temperature: form.value.temperature
    })
  } finally {
    draftTesting.value = false
  }
}

async function testSaved(row) {
  testingId.value = row.id
  try {
    const r = await request.post(`/admin/ai/model/${row.id}/test`)
    ElMessage[r.ok ? 'success' : 'error'](r.ok ? `连接正常（${r.latencyMs}ms）` : `连接失败：${r.message}`)
    load()
  } finally {
    testingId.value = null
  }
}

async function save() {
  if (!form.value.name || !form.value.baseUrl || !form.value.model) {
    return ElMessage.warning('请填写名称、接口地址与模型名')
  }
  const payload = {
    name: form.value.name, provider: form.value.provider, baseUrl: form.value.baseUrl,
    model: form.value.model, apiKey: form.value.apiKey || null,
    temperature: form.value.temperature, maxTokens: form.value.maxTokens,
    extraHeaders: form.value.extraHeaders, remark: form.value.remark, status: form.value.status
  }
  if (form.value.id) await request.put(`/admin/ai/model/${form.value.id}`, payload)
  else await request.post('/admin/ai/model', payload)
  ElMessage.success('已保存')
  formVisible.value = false
  load()
}

async function setDefault(row) {
  await request.post(`/admin/ai/model/${row.id}/default`)
  ElMessage.success(`已将「${row.name}」设为默认`)
  load()
}

async function toggle(row) {
  await request.post(`/admin/ai/model/${row.id}/status`, null, { params: { status: row.status === 1 ? 0 : 1 } })
  load()
}

async function remove(row) {
  await ElMessageBox.confirm(`删除后无法恢复，确定删除「${row.name}」？`, '删除确认', { type: 'warning' })
  await request.delete(`/admin/ai/model/${row.id}`)
  ElMessage.success('已删除')
  load()
}

onMounted(async () => {
  presets.value = await request.get('/admin/ai/model/presets')
  await load()
})
</script>

<style scoped>
.toolbar { display: flex; align-items: center; margin-bottom: 14px; }
.spacer { flex: 1; }
.code { background: #f4f6fb; padding: 2px 8px; border-radius: 4px; font-size: 12px; }
.err-tip { color: #e56; font-size: 11px; margin-top: 2px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.hint { color: #98a0ad; font-size: 12px; margin-top: 4px; }
</style>
