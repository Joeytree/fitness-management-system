<template>
  <div class="page-card">
    <el-tabs v-model="tab">
      <!-- 训练反馈 -->
      <el-tab-pane label="训练反馈" name="feedback">
        <div class="toolbar">
          <el-select v-model="fbStudent" placeholder="按学员筛选" clearable filterable style="width:200px" @change="loadFeedback">
            <el-option v-for="s in students" :key="s.studentId" :label="s.nickname" :value="s.studentId" />
          </el-select>
          <div class="spacer"></div>
          <div class="muted">共 {{ feedbacks.length }} 条反馈</div>
        </div>
        <el-table :data="feedbacks" stripe>
          <el-table-column label="学员" width="120">
            <template #default="{ row }">{{ studentName(row.studentId) }}</template>
          </el-table-column>
          <el-table-column label="自评" width="80">
            <template #default="{ row }">{{ diffText(row.difficulty) }}</template>
          </el-table-column>
          <el-table-column prop="content" label="反馈内容" min-width="180" show-overflow-tooltip />
          <el-table-column label="教练点评" min-width="180">
            <template #default="{ row }">
              <span v-if="row.reply">{{ row.reply }}</span>
              <el-tag v-else size="small" type="info" effect="plain">待点评</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="反馈时间" width="170" />
          <el-table-column label="操作" width="90" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openReply(row)">{{ row.reply ? '修改' : '点评' }}</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <!-- 消息 -->
      <el-tab-pane label="消息沟通" name="message">
        <div class="toolbar">
          <span style="font-weight:600">学员：</span>
          <el-select v-model="msgStudent" filterable placeholder="选择学员" style="width:220px" @change="loadMessages">
            <el-option v-for="s in students" :key="s.studentId" :label="s.nickname" :value="s.studentId" />
          </el-select>
        </div>
        <div v-if="msgStudent" class="chat-box">
          <div class="chat-list">
            <div v-for="m in messages" :key="m.id" class="chat-row" :class="m.senderType === 1 ? 'me' : 'them'">
              <div class="chat-bubble">
                <div class="chat-text">{{ m.content }}</div>
                <img v-if="m.image" :src="fullUrl(m.image)" class="chat-img" />
                <div class="chat-time">{{ m.createTime }}</div>
              </div>
            </div>
          </div>
          <div class="chat-input">
            <el-input v-model="msgText" placeholder="输入消息…" @keyup.enter="sendMsg" />
            <el-button type="primary" @click="sendMsg">发送</el-button>
          </div>
        </div>
        <el-empty v-else description="请选择学员查看消息" />
      </el-tab-pane>

      <!-- 姿势点评 -->
      <el-tab-pane label="动作姿势点评" name="posture">
        <div class="toolbar">
          <el-select v-model="poStudent" placeholder="按学员筛选" clearable filterable style="width:200px" @change="loadPostures">
            <el-option v-for="s in students" :key="s.studentId" :label="s.nickname" :value="s.studentId" />
          </el-select>
          <div class="spacer"></div>
          <div class="muted">共 {{ postures.length }} 条</div>
        </div>
        <el-table :data="postures" stripe>
          <el-table-column label="学员" width="120">
            <template #default="{ row }">{{ studentName(row.studentId) }}</template>
          </el-table-column>
          <el-table-column label="类型" width="80">
            <template #default="{ row }">{{ row.mediaType === 2 ? '视频' : '图片' }}</template>
          </el-table-column>
          <el-table-column prop="description" label="描述" min-width="160" show-overflow-tooltip />
          <el-table-column label="教练点评" min-width="180">
            <template #default="{ row }">
              <span v-if="row.reply">{{ row.reply }}</span>
              <el-tag v-else size="small" type="info" effect="plain">待点评</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="提交时间" width="170" />
          <el-table-column label="操作" width="90" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openPostureReply(row)">{{ row.reply ? '修改' : '点评' }}</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <!-- 反馈点评弹窗 -->
    <el-dialog v-model="replyVisible" title="点评反馈" width="460px">
      <el-input v-model="replyText" type="textarea" :rows="3" placeholder="输入点评内容" />
      <template #footer>
        <el-button @click="replyVisible = false">取消</el-button>
        <el-button type="primary" @click="saveFeedbackReply">提交</el-button>
      </template>
    </el-dialog>

    <!-- 姿势点评弹窗 -->
    <el-dialog v-model="postureReplyVisible" title="动作姿势点评" width="480px">
      <div class="muted" style="margin-bottom:8px">{{ postureReply.description }}</div>
      <div v-if="postureReply.mediaUrls" style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:10px">
        <img v-for="(u,i) in mediaList" :key="i" :src="fullUrl(u)" style="width:80px;height:80px;object-fit:cover;border-radius:6px" />
      </div>
      <el-input v-model="postureReply.reply" type="textarea" :rows="3" placeholder="输入点评内容" />
      <template #footer>
        <el-button @click="postureReplyVisible = false">取消</el-button>
        <el-button type="primary" @click="savePostureReply">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../../api/request'

const tab = ref('feedback')
const students = ref([])
const feedbacks = ref([])
const messages = ref([])
const postures = ref([])
const fbStudent = ref(null)
const msgStudent = ref(null)
const poStudent = ref(null)
const msgText = ref('')
const replyVisible = ref(false)
const replyText = ref('')
const replyTarget = ref(null)
const postureReplyVisible = ref(false)
const postureReply = ref({})

const mediaList = computed(() => (postureReply.value.mediaUrls || '').split(',').filter(Boolean))

function fullUrl(u) {
  if (!u) return ''
  return u.startsWith('http') ? u : 'http://localhost:8081' + u
}
function studentName(id) { const s = students.value.find(x => x.studentId === id); return s ? s.nickname : ('ID ' + id) }
function diffText(f) { return { 1: '太简单', 2: '适中', 3: '太难' }[f] || '—' }

async function loadStudents() {
  const data = await request.get('/coach/student', { params: { page: 1, pageSize: 100 } })
  students.value = data.list
}
async function loadFeedback() {
  feedbacks.value = await request.get('/coach/feedback', { params: { studentId: fbStudent.value || undefined } })
}
async function loadMessages() {
  if (!msgStudent.value) return
  messages.value = await request.get('/coach/message', { params: { studentId: msgStudent.value } })
}
async function loadPostures() {
  postures.value = await request.get('/coach/posture', { params: { studentId: poStudent.value || undefined } })
}

function openReply(row) { replyTarget.value = row; replyText.value = row.reply || ''; replyVisible.value = true }
async function saveFeedbackReply() {
  await request.post(`/coach/feedback/${replyTarget.value.id}/reply`, { reply: replyText.value })
  ElMessage.success('已点评')
  replyVisible.value = false
  loadFeedback()
}

async function sendMsg() {
  if (!msgText.value.trim()) return
  await request.post('/coach/message', { studentId: msgStudent.value, content: msgText.value })
  msgText.value = ''
  loadMessages()
}

function openPostureReply(row) { postureReply.value = { ...row }; postureReplyVisible.value = true }
async function savePostureReply() {
  await request.post(`/coach/posture/${postureReply.value.id}/reply`, { reply: postureReply.value.reply, replyImage: postureReply.value.replyImage })
  ElMessage.success('已点评')
  postureReplyVisible.value = false
  loadPostures()
}

onMounted(() => { loadStudents(); loadFeedback(); loadPostures() })
</script>

<style scoped>
.chat-box { border: 1px solid #ebeef5; border-radius: 8px; overflow: hidden }
.chat-list { height: 380px; overflow-y: auto; padding: 16px; background: #fafafa }
.chat-row { display: flex; margin-bottom: 12px }
.chat-row.me { justify-content: flex-end }
.chat-row.them { justify-content: flex-start }
.chat-bubble { max-width: 70%; padding: 8px 12px; border-radius: 8px; background: #fff; box-shadow: 0 1px 2px rgba(0,0,0,.06) }
.chat-row.me .chat-bubble { background: #d9f3e6 }
.chat-text { white-space: pre-wrap; word-break: break-all }
.chat-img { max-width: 160px; border-radius: 6px; margin-top: 6px }
.chat-time { font-size: 11px; color: #c0c4cc; margin-top: 4px }
.chat-input { display: flex; gap: 8px; padding: 12px; border-top: 1px solid #ebeef5 }
</style>
