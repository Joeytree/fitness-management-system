<template>
  <view class="chat-page">
    <view class="session-bar">
      <text class="session-title">AI 私教对话</text>
      <view class="session-actions">
        <text class="session-act" @click="newSession">＋ 新对话</text>
        <text class="session-act" @click="goSessions">历史</text>
      </view>
    </view>
    <scroll-view scroll-y class="msg-list" :scroll-into-view="scrollTo" scroll-with-animation>
      <view v-if="!messages.length && !waiting" class="empty-tip">
        <text class="empty-emoji">🤖</text>
        <text class="empty-text">我是你的 AI 私教\n描述训练目标、器械和时间，我来为你定制课程</text>
      </view>

      <view v-for="(m, i) in messages" :key="i" class="msg-row" :class="m.role">
        <view v-if="m.role === 'assistant'" class="avatar ai">🤖</view>
        <view class="bubble" :class="m.role">
          <text v-if="m.content" class="bubble-text">{{ m.content }}</text>
          <view v-if="m.type === 'course' && m.data && m.data.course" class="course-card">
            <view class="cc-head">
              <text class="cc-name">{{ m.data.course.name }}</text>
              <text class="cc-badge">{{ m.data.course.duration }}分钟 · 约{{ m.data.course.calorie }}千卡</text>
            </view>
            <view class="cc-list">
              <view v-for="a in m.data.course.actions" :key="a.actionId" class="cc-item">
                <text class="cc-role">{{ roleIcon(a.role) }}</text>
                <text class="cc-aname">{{ a.name }}</text>
                <text class="cc-sets">{{ a.sets }}×{{ a.reps }}</text>
              </view>
            </view>
            <view class="cc-btn" @click="startTrain(m.data.courseId)">开始训练</view>
          </view>
          <view v-if="m.type === 'plan' && m.data" class="course-card">
            <view class="cc-head">
              <text class="cc-name">{{ m.data.name }}</text>
              <text class="cc-badge">共 {{ (m.data.days || []).length }} 次课程</text>
            </view>
            <view class="cc-list">
              <view v-for="d in (m.data.days || []).slice(0, 8)" :key="d.dayNo" class="cc-item">
                <text class="cc-role">📅</text>
                <text class="cc-aname">第{{ d.dayNo }}天 · {{ d.courseName }}</text>
              </view>
              <text v-if="(m.data.days || []).length > 8" class="cc-more">… 共 {{ m.data.days.length }} 天</text>
            </view>
            <view class="cc-btn" @click="goPlan(m.data.planId)">查看计划</view>
          </view>
          <view v-if="m.role === 'assistant' && m.citations && m.citations.length" class="cite-block">
            <text class="cite-label">参考资料</text>
            <view v-for="c in m.citations" :key="c.chunkId" class="cite-item" @click="openCite(c.chunkId)">
              <text class="cite-idx">[{{ c.index }}]</text>
              <text class="cite-title">{{ c.title }}</text>
              <text class="cite-arrow">›</text>
            </view>
          </view>
          <view v-if="m.role === 'assistant' && m.logId" class="fb-row">
            <text class="fb-btn" :class="{ on: m.fb === 1 }" @click="sendFb(m, 1)">👍 有用</text>
            <text class="fb-btn" :class="{ on: m.fb === 2 }" @click="sendFb(m, 2)">👎 无用</text>
            <text class="fb-btn" @click="askHandoff(m)">转教练</text>
          </view>
        </view>
        <view v-if="m.role === 'user'" class="avatar user">{{ avatarText }}</view>
      </view>

      <view v-if="waiting" class="msg-row assistant">
        <view class="avatar ai">🤖</view>
        <view class="bubble assistant"><text class="typing">正在思考…</text></view>
      </view>
      <view id="msg-bottom" style="height: 24rpx;"></view>
    </scroll-view>

    <view v-if="!messages.length && !waiting" class="quick">
      <text class="quick-title">试试这样问</text>
      <view v-for="q in quickQuestions" :key="q" class="quick-item" @click="send(q)">{{ q }}</view>
    </view>

    <view class="input-bar">
      <input
        class="input"
        v-model="inputText"
        placeholder="如：我只有哑铃，想练胸 30 分钟"
        confirm-type="send"
        @confirm="send()"
      />
      <button class="send-btn" :disabled="!inputText.trim() || waiting" @click="send()">发送</button>
    </view>
  </view>
</template>

<script>
import config from '../../utils/config'
import { getUserInfo } from '../../utils/index'
import { get, post } from '../../utils/request'

export default {
  data() {
    return {
      messages: [],
      inputText: '',
      waiting: false,
      socketConnected: false,
      scrollTo: '',
      avatarText: '我',
      quickQuestions: [
        '我只有哑铃，想练胸 30 分钟',
        '帮我安排一次减脂训练',
        '每天要吃多少蛋白质？'
      ]
    }
  },
  onLoad(options) {
    const user = getUserInfo()
    this.avatarText = (user.nickname || '我').slice(0, 1)
    // 首页 AI 卡片可带 topic 进入，预填输入框（不自动发送，避免误触发）
    if (options && options.topic) {
      try {
        this.inputText = decodeURIComponent(options.topic)
      } catch (e) {
        this.inputText = options.topic
      }
    }
    this.connect()
    // WebSocket 心跳：每 30 秒发 ping 保活
    this.heartbeatTimer = setInterval(() => {
      if (this.socketConnected) {
        uni.sendSocketMessage({ data: JSON.stringify({ type: 'ping' }) })
      }
    }, 30000)
  },
  onShow() { this.syncSession() },
  onShow() { this.syncSession() },
  onUnload() {
    if (this.heartbeatTimer) clearInterval(this.heartbeatTimer)
    uni.closeSocket({})
  },
  methods: {
    connect() {
      const token = uni.getStorageSync('token')
      if (!token) {
        uni.showToast({ title: '请先登录', icon: 'none' })
        setTimeout(() => uni.navigateTo({ url: '/pages/login/index' }), 600)
        return
      }
      uni.connectSocket({ url: config.WS_URL + '?token=' + token, complete: () => {} })
      uni.onSocketOpen(() => { this.socketConnected = true })
      uni.onSocketMessage((res) => this.onMessage(res.data))
      uni.onSocketClose(() => { this.socketConnected = false })
      uni.onSocketError(() => { this.socketConnected = false })
    },
    send(text) {
      const content = (text || this.inputText || '').trim()
      if (!content || this.waiting) return
      if (!this.socketConnected) {
        uni.showToast({ title: '连接中，请稍候', icon: 'none' })
        return
      }
      this.pushMsg('user', content, 'text')
      this.inputText = ''
      this.waiting = true
      this.pushMsg('assistant', '', 'text')
      this.scrollBottom()
      uni.sendSocketMessage({ data: JSON.stringify({ type: 'message', content }) })
    },
    onMessage(data) {
      let msg
      try { msg = JSON.parse(data) } catch (e) { return }
      if (msg.type === 'chunk') {
        this.appendChunk(msg.content || '')
        this.scrollBottom()
      } else if (msg.type === 'done') {
        this.finish(msg.data || {})
      } else if (msg.type === 'error') {
        this.waiting = false
        this.replaceLastAssistant(msg.content || '服务出错了，请重试', 'text', null)
        this.scrollBottom()
      }
    },
    appendChunk(text) {
      const msgs = this.messages
      for (let i = msgs.length - 1; i >= 0; i--) {
        if (msgs[i].role === 'assistant') { msgs[i].content += text; break }
      }
    },
    finish(data) {
      this.waiting = false
      const d = data.data
      const logId = d && d.logId ? d.logId : null
      if (data.type === 'course' && d && d.course) {
        this.replaceLastAssistant(data.content || '', 'course', d, logId)
      } else if (data.type === 'plan' && d) {
        this.replaceLastAssistant(data.content || '', 'plan', d, logId)
      } else {
        this.replaceLastAssistant(data.content || '', data.type || 'text', null, logId)
      }
      this.attachCitations(d)
      this.scrollBottom()
    },
    // 把引用清单挂到最近一条助手消息上（F-03）
    attachCitations(d) {
      if (!d || !Array.isArray(d.citations) || !d.citations.length) return
      for (let i = this.messages.length - 1; i >= 0; i--) {
        if (this.messages[i].role === 'assistant') {
          this.messages[i].citations = d.citations
          break
        }
      }
    },
    openCite(chunkId) {
      uni.navigateTo({ url: '/pages/ai/citation?chunkId=' + chunkId })
    },
    replaceLastAssistant(content, type, data, logId) {
      const msgs = this.messages
      for (let i = msgs.length - 1; i >= 0; i--) {
        if (msgs[i].role === 'assistant') {
          msgs[i].content = content
          msgs[i].type = type
          msgs[i].data = data
          msgs[i].logId = logId
          break
        }
      }
    },
    async sendFb(m, type) {
      if (!m.logId) return
      if (type === 2) {
        // 无用需选原因，用于知识修订归因（F-05）
        uni.showActionSheet({
          itemList: ['答非所问', '内容有误', '信息过时', '太笼统', '其他'],
          success: (res) => {
            const codes = ['OFF_TOPIC', 'WRONG_FACT', 'OUTDATED', 'TOO_VAGUE', 'OTHER']
            this.doFb(m, 2, codes[res.tapIndex])
          }
        })
        return
      }
      this.doFb(m, 1, null)
    },
    async doFb(m, type, reasonCode) {
      try {
        await post('/ai/qa/feedback', { logId: m.logId, type, reasonCode })
        m.fb = type
        uni.showToast({ title: type === 1 ? '感谢反馈' : '已记录，我们会改进', icon: 'none' })
      } catch (e) { /* 已提示 */ }
    },
    async askHandoff(m) {
      if (!m.logId) return
      try {
        await post('/ai/qa/handoff', { logId: m.logId })
        uni.showToast({ title: '已转给教练，稍后回复', icon: 'none' })
      } catch (e) { /* 已提示 */ }
    },
    pushMsg(role, content, type) {
      this.messages.push({ role, content, type })
    },
    startTrain(courseId) {
      uni.navigateTo({ url: '/pages/course/train?id=' + courseId })
    },
    goPlan(planId) {
      uni.navigateTo({ url: '/pages/plan/detail?id=' + planId })
    },
    async syncSession() {
      try {
        const hist = await get('/ai/session')
        if (Array.isArray(hist)) {
          this.messages = hist
            .filter(m => m && m.content)
            .map(m => ({ role: m.role, content: m.content, type: 'text', data: null }))
        }
      } catch (e) { /* 未登录或异常时保持现状 */ }
    },
    async newSession() {
      try {
        await post('/ai/session/new')
        this.messages = []
        this.waiting = false
        uni.showToast({ title: '已开始新对话', icon: 'none' })
      } catch (e) { /* 已提示 */ }
    },
    goSessions() { uni.navigateTo({ url: '/pages/ai/sessions' }) },
    scrollBottom() {
      this.$nextTick(() => { this.scrollTo = 'msg-bottom' })
    },
    roleIcon(role) {
      return { '热身': '🔥', '主项': '💪', '辅助': '🏋️', '收尾': '🧘' }[role] || '•'
    }
  }
}
</script>

<style>
.session-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16rpx 28rpx;
  background: #fff;
  border-bottom: 1rpx solid #eef1ef;
}
.session-title { font-size: 26rpx; font-weight: 600; color: #3c4a44; }
.session-actions { display: flex; gap: 22rpx; }
.session-act { font-size: 24rpx; color: #10b981; }
.cite-block {
  margin-top: 12rpx;
  padding-top: 10rpx;
  border-top: 1rpx dashed #dfe6e2;
}
.cite-label { font-size: 20rpx; color: #9aa8a1; }
.cite-item {
  display: flex;
  align-items: center;
  gap: 8rpx;
  padding: 8rpx 0;
}
.cite-idx { font-size: 20rpx; color: #0e8f64; flex-shrink: 0; }
.cite-title {
  flex: 1;
  font-size: 22rpx;
  color: #2f7d5d;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.cite-arrow { font-size: 24rpx; color: #b6c2bb; flex-shrink: 0; }
.fb-row {
  display: flex;
  gap: 18rpx;
  margin-top: 12rpx;
  padding-top: 10rpx;
  border-top: 1rpx solid rgba(16, 185, 129, 0.12);
}
.fb-btn {
  font-size: 22rpx;
  color: #8b968f;
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  background: #f5f7f6;
}
.fb-btn.on {
  color: #0e8f64;
  background: #e7f7f0;
  font-weight: 600;
}
page {
  height: 100%;
  background: #f5f6f8;
}
.chat-page {
  display: flex;
  flex-direction: column;
  height: 100vh;
}
.msg-list {
  flex: 1;
  height: 0;
  padding: 24rpx 24rpx 0;
  box-sizing: border-box;
}
.empty-tip {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 16rpx;
  padding: 80rpx 40rpx;
}
.empty-emoji { font-size: 96rpx; }
.empty-text {
  font-size: 26rpx;
  color: #9ca3af;
  text-align: center;
  line-height: 1.6;
  white-space: pre-line;
}
.msg-row {
  display: flex;
  align-items: flex-start;
  margin-bottom: 28rpx;
}
.msg-row.user { flex-direction: row-reverse; }
.avatar {
  width: 72rpx;
  height: 72rpx;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 40rpx;
  flex-shrink: 0;
}
.avatar.ai { background: #ecfdf5; }
.avatar.user {
  background: linear-gradient(135deg, #34d399, #10b981);
  color: #fff;
  font-size: 28rpx;
}
.bubble {
  max-width: 72%;
  margin: 0 16rpx;
  padding: 20rpx 24rpx;
  border-radius: 20rpx;
  font-size: 28rpx;
  line-height: 1.6;
}
.bubble.assistant {
  background: #fff;
  color: #1f2937;
  border-top-left-radius: 6rpx;
  box-shadow: 0 4rpx 16rpx rgba(16, 185, 129, 0.06);
}
.bubble.user {
  background: linear-gradient(135deg, #34d399, #10b981);
  color: #fff;
  border-top-right-radius: 6rpx;
}
.bubble-text { word-break: break-all; white-space: pre-wrap; }
.typing { color: #9ca3af; }
.course-card {
  background: #f8fafc;
  border: 1rpx solid #e5e8ef;
  border-radius: 16rpx;
  padding: 20rpx;
  margin-top: 4rpx;
}
.cc-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12rpx;
}
.cc-name { font-size: 28rpx; font-weight: 700; color: #111827; }
.cc-badge { font-size: 20rpx; color: #10b981; background: #ecfdf5; padding: 4rpx 12rpx; border-radius: 999rpx; }
.cc-item {
  display: flex;
  align-items: center;
  gap: 12rpx;
  padding: 10rpx 0;
  border-bottom: 1rpx solid #f1f3f5;
}
.cc-item:last-child { border-bottom: none; }
.cc-role { width: 44rpx; text-align: center; font-size: 24rpx; flex-shrink: 0; }
.cc-aname { flex: 1; font-size: 26rpx; color: #374151; }
.cc-sets { font-size: 24rpx; color: #10b981; font-weight: 600; }
.cc-more { font-size: 22rpx; color: #9ca3af; padding: 8rpx 0; }
.cc-btn {
  margin-top: 16rpx;
  height: 64rpx;
  line-height: 64rpx;
  text-align: center;
  background: linear-gradient(135deg, #34d399, #10b981);
  color: #fff;
  font-size: 26rpx;
  border-radius: 999rpx;
}
.quick {
  padding: 0 24rpx 20rpx;
  display: flex;
  flex-wrap: wrap;
  gap: 16rpx;
  align-items: center;
}
.quick-title { font-size: 24rpx; color: #9ca3af; width: 100%; }
.quick-item {
  font-size: 26rpx;
  color: #059669;
  background: #ecfdf5;
  border: 1rpx solid #a7f3d0;
  padding: 12rpx 24rpx;
  border-radius: 999rpx;
}
.input-bar {
  display: flex;
  align-items: center;
  gap: 16rpx;
  padding: 16rpx 24rpx 30rpx;
  background: #fff;
  box-shadow: 0 -4rpx 16rpx rgba(16, 185, 129, 0.06);
}
.input {
  flex: 1;
  height: 76rpx;
  background: #f5f6f8;
  border-radius: 999rpx;
  padding: 0 28rpx;
  font-size: 28rpx;
}
.send-btn {
  flex-shrink: 0;
  width: 132rpx;
  height: 76rpx;
  line-height: 76rpx;
  background: linear-gradient(135deg, #34d399, #10b981);
  color: #fff;
  font-size: 28rpx;
  border-radius: 999rpx;
  padding: 0;
  margin: 0;
}
.send-btn[disabled] { opacity: 0.5; color: #fff; background: #cbd5d1; }
</style>
