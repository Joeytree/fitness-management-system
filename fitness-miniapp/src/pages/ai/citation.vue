<template>
  <view class="cite-page">
    <view v-if="loading" class="tip">加载中…</view>
    <view v-else-if="error" class="tip">{{ error }}</view>
    <view v-else class="card">
      <view class="head">
        <text class="badge">{{ doc.category || '知识' }}</text>
        <text class="title">{{ doc.title || doc.question || '' }}</text>
      </view>
      <text class="content">{{ doc.answer || doc.content || '' }}</text>
      <view v-if="doc.source" class="source">来源：{{ doc.source }}</view>
      <view class="disclaimer">{{ doc.disclaimer }}</view>
    </view>
  </view>
</template>

<script>
import { get } from '../../utils/request'

export default {
  data() {
    return {
      chunkId: null,
      loading: true,
      error: '',
      doc: {}
    }
  },
  onLoad(options) {
    this.chunkId = options && options.chunkId ? options.chunkId : null
    if (!this.chunkId) {
      this.loading = false
      this.error = '缺少引用标识'
      return
    }
    this.load()
  },
  methods: {
    async load() {
      try {
        const res = await get('/ai/knowledge/' + this.chunkId)
        this.doc = res || {}
      } catch (e) {
        this.error = '该引用内容已下线或不可查看'
      } finally {
        this.loading = false
      }
    }
  }
}
</script>

<style>
page { background: #f5f6f8; }
.cite-page { padding: 28rpx; }
.tip {
  padding: 120rpx 0;
  text-align: center;
  font-size: 26rpx;
  color: #9ca3af;
}
.card {
  background: #fff;
  border-radius: 20rpx;
  padding: 32rpx 28rpx;
  box-shadow: 0 6rpx 24rpx rgba(16, 185, 129, 0.06);
}
.head { margin-bottom: 20rpx; }
.badge {
  display: inline-block;
  font-size: 20rpx;
  color: #0e8f64;
  background: #e7f7f0;
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  margin-bottom: 12rpx;
}
.title {
  display: block;
  font-size: 32rpx;
  font-weight: 700;
  color: #1f2937;
  line-height: 1.5;
}
.content {
  display: block;
  font-size: 28rpx;
  color: #374151;
  line-height: 1.8;
  white-space: pre-wrap;
}
.source {
  margin-top: 24rpx;
  padding-top: 16rpx;
  border-top: 1rpx solid #f1f3f5;
  font-size: 22rpx;
  color: #9aa8a1;
}
.disclaimer {
  margin-top: 16rpx;
  font-size: 22rpx;
  color: #b0b8b3;
  line-height: 1.6;
}
</style>
