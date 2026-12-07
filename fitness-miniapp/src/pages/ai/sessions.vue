<template>
  <view class="wrap">
    <view class="head">
      <text class="hint">共 {{ total }} 个会话，点击切换；切换后回到对话页会加载该会话的历史。</text>
      <button class="new-btn" @click="createNew">＋ 新对话</button>
    </view>

    <view v-if="!list.length" class="empty">还没有会话记录</view>

    <view v-for="s in list" :key="s.sessionId" class="item" :class="{ current: s.current }" @click="use(s)">
      <view class="row">
        <text class="title">{{ s.title }}</text>
        <text v-if="s.current" class="tag">当前</text>
      </view>
      <view class="meta">
        <text>{{ s.messageCount }} 条消息</text>
        <text class="time">{{ (s.updateTime || s.createTime || '').slice(0, 16) }}</text>
      </view>
    </view>
  </view>
</template>

<script>
import { get, post } from '../../utils/request'

export default {
  data() {
    return { list: [], total: 0 }
  },
  onShow() { this.load() },
  methods: {
    async load() {
      try {
        const d = await get('/ai/session/list', { page: 1, pageSize: 30 })
        this.list = d.list || []
        this.total = d.total || 0
      } catch (e) { /* 已提示 */ }
    },
    async use(s) {
      if (s.current) return uni.navigateBack()
      try {
        await post('/ai/session/switch', { sid: s.sessionId })
        uni.showToast({ title: '已切换', icon: 'none' })
        setTimeout(() => uni.navigateBack(), 400)
      } catch (e) { /* 已提示 */ }
    },
    async createNew() {
      try {
        await post('/ai/session/new')
        uni.showToast({ title: '已新建会话', icon: 'none' })
        setTimeout(() => uni.navigateBack(), 400)
      } catch (e) { /* 已提示 */ }
    }
  }
}
</script>

<style>
.wrap { padding: 24rpx; background: #f5f6f8; min-height: 100vh; }
.head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 20rpx; }
.hint { flex: 1; font-size: 22rpx; color: #8b968f; margin-right: 16rpx; }
.new-btn { margin: 0; font-size: 24rpx; line-height: 2.2; padding: 0 24rpx; border-radius: 999rpx; background: #10b981; color: #fff; }
.empty { text-align: center; color: #9aa4ae; font-size: 26rpx; padding: 120rpx 0; }
.item { background: #fff; border-radius: 20rpx; padding: 24rpx; margin-bottom: 16rpx; border: 1rpx solid #edf1ee; }
.item.current { border-color: #10b981; background: #f4fdf9; }
.row { display: flex; align-items: center; justify-content: space-between; }
.title { font-size: 28rpx; font-weight: 600; color: #1f2937; flex: 1; overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
.tag { font-size: 20rpx; color: #0e8f64; background: #e7f7f0; padding: 2rpx 12rpx; border-radius: 999rpx; }
.meta { display: flex; justify-content: space-between; margin-top: 10rpx; font-size: 22rpx; color: #9aa4ae; }
.time { color: #b7c0ba; }
</style>
