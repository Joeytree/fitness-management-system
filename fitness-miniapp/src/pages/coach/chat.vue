<template>
  <view class="page">
    <!-- 顶部 tab -->
    <view class="tabs">
      <view v-for="t in tabs" :key="t.key" class="tab" :class="{ active: tab === t.key }" @click="switchTab(t.key)">
        {{ t.label }}
        <text v-if="t.key === 'msg' && unread > 0" class="tab-dot">{{ unread > 99 ? '99+' : unread }}</text>
      </view>
    </view>

    <!-- 消息 -->
    <view v-if="tab === 'msg'" class="panel">
      <scroll-view scroll-y class="msg-list" :scroll-into-view="'m' + lastMsgId">
        <view v-if="!messages.length" class="empty-mini">暂无消息</view>
        <view v-for="m in messages" :key="m.id" :id="'m' + m.id">
          <view v-if="m.msgType && m.msgType > 1" class="sys-row">
            <text class="sys-text">{{ m.content }}</text>
            <text class="sys-time">{{ m.createTime }}</text>
          </view>
          <view v-else class="msg-row" :class="m.senderType === 1 ? 'coach' : 'me'">
            <view class="bubble">
              <text class="bubble-text">{{ m.content }}</text>
              <image v-if="m.image" :src="fullUrl(m.image)" class="bubble-img" mode="widthFix" />
              <text class="bubble-time">{{ m.createTime }}</text>
            </view>
          </view>
        </view>
      </scroll-view>
      <view class="msg-input">
        <input v-model="msgText" class="input" placeholder="发消息给教练…" confirm-type="send" @confirm="sendMsg" />
        <button class="send-btn" @click="sendMsg">发送</button>
      </view>
    </view>

    <!-- 反馈 -->
    <view v-if="tab === 'fb'" class="panel">
      <view class="fb-form card">
        <view class="fb-row">
          <text class="fb-label">本次训练难度</text>
          <view class="diff-group">
            <view v-for="d in diffs" :key="d.v" class="diff-chip" :class="{ on: fb.difficulty === d.v }" @click="fb.difficulty = d.v">{{ d.label }}</view>
          </view>
        </view>
        <textarea v-model="fb.content" class="fb-textarea" placeholder="反馈训练感受、动作难点等…" />
        <button class="primary-btn" @click="submitFeedback">提交反馈</button>
      </view>
      <view v-for="f in feedbacks" :key="f.id" class="card fb-item">
        <view class="fb-meta">
          <text class="fb-diff">{{ diffText(f.difficulty) }}</text>
          <text class="fb-time">{{ f.createTime }}</text>
        </view>
        <text class="fb-content">{{ f.content }}</text>
        <view v-if="f.reply" class="fb-reply">
          <text class="reply-label">教练点评：</text>
          <text>{{ f.reply }}</text>
        </view>
      </view>
    </view>

    <!-- 姿势 -->
    <view v-if="tab === 'posture'" class="panel">
      <view class="card">
        <view class="fb-row">
          <text class="fb-label">上传动作</text>
          <view class="upload-btns">
            <button class="mini-btn" @click="chooseMedia('image')">选图片</button>
            <button class="mini-btn" @click="chooseMedia('video')">选视频</button>
          </view>
        </view>
        <view v-if="posture.mediaUrls" class="media-preview">
          <image v-for="(u,i) in mediaList" :key="i" :src="fullUrl(u)" class="media-img" mode="aspectFill" @click="previewMedia" />
        </view>
        <textarea v-model="posture.description" class="fb-textarea" placeholder="描述动作问题、想请教练重点看的点…" />
        <button class="primary-btn" @click="submitPosture">提交给教练</button>
      </view>
      <view v-for="p in postures" :key="p.id" class="card fb-item">
        <view class="fb-meta">
          <text class="fb-diff">{{ p.mediaType === 2 ? '视频' : '图片' }}</text>
          <text class="fb-time">{{ p.createTime }}</text>
        </view>
        <text class="fb-content">{{ p.description }}</text>
        <view v-if="p.mediaUrls" class="media-preview">
          <image v-for="(u,i) in p.mediaUrls.split(',').filter(Boolean)" :key="i" :src="fullUrl(u)" class="media-img" mode="aspectFill" />
        </view>
        <view v-if="p.reply" class="fb-reply">
          <text class="reply-label">教练点评：</text>
          <text>{{ p.reply }}</text>
        </view>
      </view>
    </view>
  </view>
</template>

<script>
import { get, post, put } from '../../utils/request'
import { fullUrl } from '../../utils/config'
import { uploadFile, chooseAndUploadImage } from '../../utils/upload'

export default {
  data() {
    return {
      tab: 'msg',
      tabs: [
        { key: 'msg', label: '消息' },
        { key: 'fb', label: '训练反馈' },
        { key: 'posture', label: '动作点评' }
      ],
      messages: [],
      unread: 0,
      msgText: '',
      diffs: [
        { v: 1, label: '偏简单' },
        { v: 2, label: '适中' },
        { v: 3, label: '偏难' }
      ],
      fb: { difficulty: 2, content: '' },
      feedbacks: [],
      posture: { mediaType: 1, mediaUrls: '', description: '' },
      postures: []
    }
  },
  computed: {
    lastMsgId() {
      return this.messages.length ? this.messages[this.messages.length - 1].id : ''
    },
    mediaList() {
      return (this.posture.mediaUrls || '').split(',').filter(Boolean)
    }
  },
  onShow() {
    this.loadUnread()
    this.loadMessages()
    this.loadFeedback()
    this.loadPostures()
  },
  methods: {
    fullUrl,
    switchTab(k) {
      this.tab = k
      if (k === 'msg') this.loadMessages()
      if (k === 'fb') this.loadFeedback()
      if (k === 'posture') this.loadPostures()
    },
    diffText(v) { return { 1: '偏简单', 2: '适中', 3: '偏难' }[v] || '—' },
    async loadUnread() {
      try { const r = await get('/coach/mine/unread'); this.unread = r.messages || 0 } catch (e) {}
    },
    async loadMessages() {
      try {
        this.messages = await get('/coach/mine/message')
        // 进入消息页即视为已读，清除未读红点
        await put('/coach/mine/messages/read')
        this.unread = 0
      } catch (e) {}
    },
    async sendMsg() {
      if (!this.msgText.trim()) return
      await post('/coach/mine/message', { content: this.msgText.trim() })
      this.msgText = ''
      this.loadMessages()
    },
    async loadFeedback() {
      try { this.feedbacks = await get('/coach/mine/feedback') } catch (e) {}
    },
    async submitFeedback() {
      if (!this.fb.content.trim()) { uni.showToast({ title: '请输入反馈内容', icon: 'none' }); return }
      await post('/coach/mine/feedback', { difficulty: this.fb.difficulty, content: this.fb.content.trim() })
      uni.showToast({ title: '已提交', icon: 'success' })
      this.fb.content = ''
      this.loadFeedback()
    },
    async loadPostures() {
      try { this.postures = await get('/coach/mine/posture') } catch (e) {}
    },
    chooseMedia(type) {
      if (type === 'image') {
        uni.chooseImage({
          count: 9,
          success: async (res) => {
            uni.showLoading({ title: '上传中' })
            const urls = []
            for (const p of res.tempFilePaths) {
              try { urls.push(await uploadFile(p)) } catch (e) {}
            }
            uni.hideLoading()
            this.posture.mediaType = 1
            this.posture.mediaUrls = urls.join(',')
          }
        })
      } else {
        uni.chooseVideo({
          maxDuration: 30,
          success: async (res) => {
            uni.showLoading({ title: '上传中' })
            const url = await uploadFile(res.tempFilePath)
            uni.hideLoading()
            this.posture.mediaType = 2
            this.posture.mediaUrls = url
          }
        })
      }
    },
    previewMedia() {
      const urls = this.mediaList.map(u => fullUrl(u))
      uni.previewImage({ urls })
    },
    async submitPosture() {
      if (!this.posture.mediaUrls) { uni.showToast({ title: '请先上传动作图片或视频', icon: 'none' }); return }
      await post('/coach/mine/posture', {
        mediaType: this.posture.mediaType,
        mediaUrls: this.posture.mediaUrls,
        description: this.posture.description
      })
      uni.showToast({ title: '已提交', icon: 'success' })
      this.posture = { mediaType: 1, mediaUrls: '', description: '' }
      this.loadPostures()
    }
  }
}
</script>

<style>
.page { min-height: 100vh; background: #f6faf8; }
.tabs { display: flex; background: #fff; padding: 0 16rpx; position: sticky; top: 0; z-index: 10; }
.tab { flex: 1; text-align: center; padding: 26rpx 0; font-size: 30rpx; color: #6b7280; border-bottom: 4rpx solid transparent; }
.tab.active { color: #10b981; font-weight: 700; border-bottom-color: #10b981; }
.panel { padding: 24rpx; }
.card { background: #fff; border-radius: 24rpx; padding: 28rpx; box-shadow: 0 6rpx 20rpx rgba(16,185,129,0.06); margin-bottom: 24rpx; }
.msg-list { height: calc(100vh - 220rpx); }
.empty-mini { text-align: center; color: #9ca3af; padding: 100rpx 0; font-size: 26rpx; }
.msg-row { display: flex; margin-bottom: 24rpx; }
.msg-row.me { justify-content: flex-end; }
.msg-row.coach { justify-content: flex-start; }
.bubble { max-width: 72%; background: #fff; border-radius: 20rpx; padding: 20rpx 24rpx; box-shadow: 0 2rpx 8rpx rgba(0,0,0,0.05); }
.msg-row.me .bubble { background: #d9f3e6; }
.bubble-text { font-size: 28rpx; color: #1f2937; word-break: break-all; }
.bubble-img { width: 320rpx; margin-top: 12rpx; border-radius: 12rpx; }
.bubble-time { display: block; font-size: 20rpx; color: #c0c4cc; margin-top: 8rpx; }
.sys-row { display: flex; flex-direction: column; align-items: center; margin: 20rpx 0 28rpx; }
.sys-text { max-width: 86%; background: #eef6f1; color: #4b6b5c; font-size: 24rpx; line-height: 1.6; padding: 14rpx 24rpx; border-radius: 12rpx; text-align: center; }
.sys-time { font-size: 20rpx; color: #b9c4be; margin-top: 6rpx; }
.tab { position: relative; }
.tab-dot { position: absolute; top: 12rpx; right: 26%; min-width: 30rpx; height: 30rpx; line-height: 30rpx; padding: 0 6rpx; background: #ef4444; color: #fff; font-size: 20rpx; border-radius: 999rpx; text-align: center; }
.msg-input { position: fixed; left: 0; right: 0; bottom: 0; display: flex; gap: 16rpx; padding: 16rpx 24rpx calc(16rpx + env(safe-area-inset-bottom)); background: #fff; border-top: 1rpx solid #f0f0f0; }
.input { flex: 1; background: #f3f4f6; border-radius: 999rpx; padding: 16rpx 28rpx; font-size: 28rpx; }
.send-btn { background: #10b981; color: #fff; font-size: 28rpx; border-radius: 999rpx; padding: 0 40rpx; height: 72rpx; line-height: 72rpx; margin: 0; }
.send-btn::after { border: none; }
.fb-row { display: flex; align-items: center; justify-content: space-between; margin-bottom: 20rpx; }
.fb-label { font-size: 28rpx; font-weight: 600; color: #374151; }
.diff-group { display: flex; gap: 12rpx; }
.diff-chip { font-size: 24rpx; padding: 8rpx 24rpx; border-radius: 999rpx; background: #f3f4f6; color: #6b7280; }
.diff-chip.on { background: #e6f7f0; color: #10b981; font-weight: 600; }
.fb-textarea { width: 100%; background: #f9fafb; border-radius: 16rpx; padding: 20rpx; font-size: 28rpx; min-height: 140rpx; box-sizing: border-box; margin-bottom: 20rpx; }
.primary-btn { background: #10b981; color: #fff; border-radius: 999rpx; font-size: 28rpx; }
.primary-btn::after { border: none; }
.fb-item .fb-meta { display: flex; justify-content: space-between; margin-bottom: 12rpx; }
.fb-diff { font-size: 22rpx; color: #10b981; background: #e6f7f0; padding: 2rpx 16rpx; border-radius: 999rpx; }
.fb-time { font-size: 22rpx; color: #9ca3af; }
.fb-content { font-size: 28rpx; color: #1f2937; }
.fb-reply { margin-top: 16rpx; padding: 16rpx; background: #f0fdf8; border-radius: 12rpx; font-size: 26rpx; color: #065f46; }
.reply-label { font-weight: 700; }
.upload-btns { display: flex; gap: 12rpx; }
.mini-btn { font-size: 24rpx; padding: 0 28rpx; height: 60rpx; line-height: 60rpx; border-radius: 999rpx; background: #e6f7f0; color: #10b981; margin: 0; }
.mini-btn::after { border: none; }
.media-preview { display: flex; flex-wrap: wrap; gap: 12rpx; margin-bottom: 20rpx; }
.media-img { width: 180rpx; height: 180rpx; border-radius: 12rpx; }
</style>
