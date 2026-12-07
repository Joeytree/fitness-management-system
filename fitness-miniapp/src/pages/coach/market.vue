<template>
  <view class="page">
    <!-- 搜索 -->
    <view class="search-bar">
      <text class="ico">🔍</text>
      <input v-model="keyword" class="search-input" placeholder="搜索教练姓名 / 擅长 / 简介"
             confirm-type="search" @confirm="reload" />
      <text v-if="keyword" class="clear" @click="clearKeyword">✕</text>
    </view>

    <!-- 擅长筛选 -->
    <scroll-view class="chips" scroll-x :show-scrollbar="false">
      <view v-for="c in specialties" :key="c" class="chip" :class="{ on: specialty === c }"
            @click="pickSpecialty(c)">{{ c }}</view>
    </scroll-view>

    <!-- 已绑定提示 -->
    <view v-if="boundCoach" class="bound-tip">
      <text>当前教练：{{ boundCoach }}</text>
      <text class="link" @click="goMine">换教练</text>
    </view>

    <!-- 列表 -->
    <view v-if="loading && !list.length" class="skeleton">
      <view v-for="i in 3" :key="i" class="sk-card"></view>
    </view>

    <view v-for="c in list" :key="c.coachId" class="card" @click="goDetail(c.coachId)">
      <view class="head">
        <image v-if="c.avatar" :src="c.avatar" class="avatar" mode="aspectFill" />
        <view v-else class="avatar avatar-ph">🏅</view>
        <view class="meta">
          <view class="row1">
            <text class="name">{{ c.nickname }}</text>
            <text class="rate" v-if="c.rating">★ {{ c.rating }}<text class="cnt">({{ c.reviewCount }})</text></text>
            <text class="rate none" v-else>暂无评价</text>
          </view>
          <view class="tags">
            <text v-for="s in splitTags(c.specialties)" :key="s" class="tag">{{ s }}</text>
          </view>
          <view class="sub">{{ c.years || '—' }} 年经验 · 带教 {{ c.studentCount }} 人</view>
        </view>
      </view>
      <view class="intro">{{ c.intro || '这位教练还没有填写简介' }}</view>
      <view class="foot">
        <text class="left">上限 {{ c.maxStudents }} 人</text>
        <text class="detail-btn">查看详情 ›</text>
      </view>
    </view>

    <view v-if="!loading && !list.length" class="empty">
      <view class="empty-ico">🧑‍🏫</view>
      <view class="empty-title">没有匹配的教练</view>
      <view class="empty-desc">{{ keyword || specialty ? '试试清空筛选条件' : '暂时没有可预约的教练，稍后再来看看' }}</view>
      <button v-if="keyword || specialty" class="btn-ghost" @click="resetAll">清空筛选</button>
    </view>

    <view v-if="list.length" class="load-more">{{ finished ? '没有更多了' : '上拉加载更多' }}</view>
  </view>
</template>

<script>
import { get } from '../../utils/request'

export default {
  data() {
    return {
      keyword: '',
      specialty: '',
      specialties: ['', '增肌', '减脂', '塑形', '瑜伽', 'HIIT', '康复拉伸'],
      list: [],
      page: 1,
      pageSize: 10,
      total: 0,
      loading: false,
      finished: false,
      boundCoach: ''
    }
  },
  onShow() { this.reload(); this.loadBound() },
  onReachBottom() { this.loadMore() },
  methods: {
    async loadBound() {
      try {
        const d = await get('/coach/mine/binding')
        const b = d && d.bound
        this.boundCoach = b ? (b.coachName || '已绑定教练') : ''
      } catch (e) { /* 未登录或未绑定 */ }
    },
    async load(reset) {
      if (this.loading) return
      if (reset) { this.page = 1; this.finished = false }
      this.loading = true
      try {
        const d = await get('/coach-market/list', {
          keyword: this.keyword || undefined,
          specialty: this.specialty || undefined,
          page: this.page,
          pageSize: this.pageSize
        })
        const rows = d.list || []
        this.list = reset ? rows : this.list.concat(rows)
        this.total = d.total || 0
        this.finished = this.list.length >= this.total
      } finally {
        this.loading = false
      }
    },
    reload() { this.load(true) },
    loadMore() {
      if (this.loading || this.finished) return
      this.page += 1
      this.load(false)
    },
    pickSpecialty(c) {
      if (this.specialty === c) return
      this.specialty = c
      this.reload()
    },
    clearKeyword() { this.keyword = ''; this.reload() },
    resetAll() { this.keyword = ''; this.specialty = ''; this.reload() },
    splitTags(s) { return (s || '').split(',').filter(Boolean).slice(0, 3) },
    goDetail(id) { uni.navigateTo({ url: '/pages/coach/detail?id=' + id }) },
    goMine() { uni.navigateTo({ url: '/pages/coach/binding' }) }
  }
}
</script>

<style>
.page { padding: 24rpx; min-height: 100vh; background: #f6faf8; padding-bottom: 60rpx; }
.search-bar { display: flex; align-items: center; gap: 12rpx; background: #fff; border-radius: 999rpx; padding: 0 28rpx; height: 80rpx; box-shadow: 0 6rpx 20rpx rgba(16,185,129,0.06); }
.search-input { flex: 1; font-size: 27rpx; }
.ico { font-size: 26rpx; }
.clear { color: #9ca3af; font-size: 26rpx; padding: 0 8rpx; }
.chips { white-space: nowrap; margin: 20rpx 0 8rpx; }
.chip { display: inline-block; padding: 10rpx 26rpx; margin-right: 14rpx; border-radius: 999rpx; background: #fff; color: #6b7280; font-size: 25rpx; border: 1rpx solid #e5e7eb; }
.chip.on { background: #10b981; color: #fff; border-color: #10b981; }
.bound-tip { display: flex; justify-content: space-between; align-items: center; background: #e6f7f0; color: #0e8f64; font-size: 25rpx; padding: 16rpx 24rpx; border-radius: 16rpx; margin: 8rpx 0 16rpx; }
.link { color: #10b981; font-weight: 600; }
.card { background: #fff; border-radius: 24rpx; padding: 26rpx; margin-top: 20rpx; box-shadow: 0 6rpx 20rpx rgba(16,185,129,0.06); }
.head { display: flex; gap: 20rpx; }
.avatar { width: 104rpx; height: 104rpx; border-radius: 50%; background: #e6f7f0; flex: none; }
.avatar-ph { display: flex; align-items: center; justify-content: center; font-size: 48rpx; }
.meta { flex: 1; min-width: 0; }
.row1 { display: flex; align-items: baseline; gap: 14rpx; }
.name { font-size: 32rpx; font-weight: 700; color: #1f2937; }
.rate { font-size: 24rpx; color: #f59e0b; }
.rate.none { color: #9ca3af; }
.cnt { color: #9ca3af; font-size: 22rpx; margin-left: 4rpx; }
.tags { margin-top: 10rpx; display: flex; gap: 10rpx; flex-wrap: wrap; }
.tag { background: #e6f7f0; color: #0e8f64; font-size: 22rpx; padding: 4rpx 16rpx; border-radius: 999rpx; }
.sub { margin-top: 10rpx; font-size: 24rpx; color: #9ca3af; }
.intro { margin-top: 18rpx; font-size: 25rpx; color: #6b7280; line-height: 1.6; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.foot { margin-top: 18rpx; padding-top: 16rpx; border-top: 1rpx solid #f1f5f9; display: flex; justify-content: space-between; align-items: center; }
.left { font-size: 23rpx; color: #9ca3af; }
.detail-btn { font-size: 26rpx; color: #10b981; font-weight: 600; }
.skeleton { margin-top: 20rpx; }
.sk-card { height: 240rpx; border-radius: 24rpx; background: #eef4f1; margin-bottom: 20rpx; }
.empty { text-align: center; padding: 140rpx 60rpx 0; }
.empty-ico { font-size: 100rpx; }
.empty-title { font-size: 32rpx; font-weight: 700; color: #374151; margin-top: 20rpx; }
.empty-desc { font-size: 25rpx; color: #9ca3af; margin-top: 14rpx; line-height: 1.6; }
.btn-ghost { margin-top: 30rpx; background: #fff; color: #10b981; border: 1rpx solid #10b981; border-radius: 999rpx; font-size: 26rpx; width: 240rpx; }
.btn-ghost::after { border: none; }
.load-more { text-align: center; color: #b6c0ba; font-size: 23rpx; padding: 28rpx 0; }
</style>
