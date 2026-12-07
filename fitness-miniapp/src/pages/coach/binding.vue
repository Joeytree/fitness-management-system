<template>
  <view class="page">
    <!-- 已绑定教练 -->
    <view v-if="bound" class="card bound-card">
      <view class="bound-head">
        <view class="coach-avatar">🏅</view>
        <view class="bound-info">
          <view class="coach-name">{{ bound.coachName || '教练' }}</view>
          <view class="coach-group">
            <text class="tag" v-if="bound.groupName">{{ bound.groupName }}</text>
            <text class="tag tag-green">已绑定</text>
          </view>
          <view class="coach-time">绑定于 {{ bound.createTime || '' }}</view>
        </view>
      </view>
      <view class="bound-actions">
        <button class="btn-mini ghost" @click="goMarket">换教练</button>
        <button class="unbind-btn" @click="doUnbind">退出绑定</button>
      </view>
    </view>

    <!-- 待确认邀请 -->
    <view v-if="invitations.length" class="section-title">待处理邀请</view>
    <view v-for="inv in invitations" :key="inv.coachId" class="card invite-card">
      <view class="invite-info">
        <view class="coach-name">{{ inv.coachName || '教练' }}</view>
        <view class="coach-time">
          {{ inv.initiator === 1 ? '邀请时间' : '申请时间' }} {{ inv.createTime || '' }}
          <text v-if="inv.initiator === 2"> · 等待教练确认</text>
        </view>
        <view v-if="inv.note" class="coach-time">{{ inv.note }}</view>
      </view>
      <view class="invite-actions" v-if="inv.initiator !== 2">
        <button class="btn-reject" @click="doReject(inv)">拒绝</button>
        <button class="btn-accept" @click="doAccept(inv)">接受</button>
      </view>
      <text v-else class="status-tag st-0">待教练确认</text>
    </view>

    <!-- 无绑定无邀请 -->
    <view v-if="!bound && !invitations.length" class="empty">
      <view class="empty-ico">🤝</view>
      <view class="empty-title">还没有教练</view>
      <view class="empty-desc">去教练市场挑一位合适的教练，申请通过后即可开始上课。</view>
      <button class="btn-market" @click="goMarket">去教练市场</button>
    </view>

    <!-- 我的申请 -->
    <view v-if="applies.length" class="section-title">我的申请</view>
    <view v-for="a in applies" :key="a.coachId + '-' + a.status" class="card apply-card">
      <view class="invite-info">
        <view class="coach-name">{{ a.coachName }}</view>
        <view class="coach-time">{{ a.note || '未填写诉求' }}</view>
      </view>
      <text class="status-tag" :class="'st-' + a.status">{{ ['待确认', '已通过', '已拒绝'][a.status] }}</text>
    </view>

    <!-- 我的预约 -->
    <view v-if="bookings.length" class="section-title">我的预约</view>
    <view v-for="b in bookings" :key="b.bookingId" class="card booking-card">
      <view class="bk-main">
        <view class="bk-time">{{ (b.date || '').slice(5) }} {{ (b.start || '').slice(0, 5) }}-{{ (b.end || '').slice(0, 5) }}</view>
        <view class="coach-time">{{ b.coachName }} · {{ ['待确认', '已确认', '已取消', '已完成', '爽约'][b.status] }}</view>
      </view>
      <view class="bk-actions">
        <button v-if="b.cancellable" class="btn-mini ghost" @click="cancelBooking(b)">取消</button>
        <button v-if="b.ratable" class="btn-mini" @click="rateBooking(b)">去评分</button>
        <text v-else-if="b.rating" class="rated">已评价 ★{{ b.rating }}</text>
      </view>
    </view>
  </view>
</template>

<script>
import { get, post, put, del } from '../../utils/request'

export default {
  data() {
    return {
      bound: null,
      invitations: [],
      applies: [],
      bookings: []
    }
  },
  onShow() {
    this.load()
  },
  methods: {
    async load() {
      try {
        const data = await get('/coach/mine/binding')
        this.bound = data.bound
        this.invitations = data.invitations || []
      } catch (e) {}
      try { this.applies = await get('/coach-market/apply/mine') } catch (e) { this.applies = [] }
      try { this.bookings = await get('/coach-market/booking/mine') } catch (e) { this.bookings = [] }
    },
    doAccept(inv) {
      uni.showModal({
        title: '接受绑定',
        content: `确认成为「${inv.coachName || '该教练'}」的学员吗？`,
        success: async (res) => {
          if (!res.confirm) return
          await post('/coach/mine/binding/accept', { coachId: inv.coachId })
          uni.showToast({ title: '绑定成功', icon: 'success' })
          this.load()
        }
      })
    },
    goMarket() { uni.navigateTo({ url: '/pages/coach/market' }) },
    cancelBooking(b) {
      uni.showModal({
        title: '取消预约',
        content: `确认取消 ${(b.date || '').slice(5)} ${(b.start || '').slice(0, 5)} 的课程？开课前 2 小时内需联系教练。`,
        success: async (r) => {
          if (!r.confirm) return
          try {
            await put(`/coach-market/booking/${b.bookingId}/cancel`)
            uni.showToast({ title: '已取消', icon: 'success' })
            this.load()
          } catch (e) { /* 已提示 */ }
        }
      })
    },
    rateBooking(b) {
      uni.showActionSheet({
        itemList: ['5 星 非常满意', '4 星 满意', '3 星 一般', '2 星 不太满意', '1 星 不满意'],
        success: async (r) => {
          const rating = 5 - r.tapIndex
          try {
            await post(`/coach-market/booking/${b.bookingId}/rating`, { rating })
            uni.showToast({ title: '感谢评价', icon: 'success' })
            this.load()
          } catch (e) { /* 已提示 */ }
        }
      })
    },
    doReject(inv) {
      uni.showModal({
        title: '拒绝邀请',
        content: '确认拒绝该教练的邀请吗？',
        success: async (res) => {
          if (!res.confirm) return
          await post('/coach/mine/binding/reject', { coachId: inv.coachId })
          this.load()
        }
      })
    },
    doUnbind() {
      uni.showModal({
        title: '退出绑定',
        content: '退出后教练将无法查看你的训练数据与互动，确认退出？',
        success: async (res) => {
          if (!res.confirm) return
          await del('/coach/mine/binding')
          uni.showToast({ title: '已退出绑定', icon: 'success' })
          this.load()
        }
      })
    }
  }
}
</script>

<style>
.page { padding: 24rpx; min-height: 100vh; background: #f6faf8; }
.card { background: #fff; border-radius: 28rpx; padding: 32rpx; box-shadow: 0 6rpx 20rpx rgba(16,185,129,0.06); margin-bottom: 24rpx; }
.bound-head { display: flex; align-items: center; gap: 24rpx; }
.coach-avatar { width: 110rpx; height: 110rpx; border-radius: 50%; background: #e6f7f0; display: flex; align-items: center; justify-content: center; font-size: 52rpx; }
.bound-info { flex: 1; }
.coach-name { font-size: 34rpx; font-weight: 700; color: #1f2937; }
.coach-group { margin-top: 10rpx; display: flex; gap: 12rpx; }
.tag { background: #f3f4f6; color: #6b7280; font-size: 22rpx; padding: 4rpx 18rpx; border-radius: 999rpx; }
.tag-green { background: #e6f7f0; color: #10b981; }
.coach-time { margin-top: 10rpx; font-size: 24rpx; color: #9ca3af; }
.unbind-btn { margin-top: 28rpx; background: #fff; color: #ef4444; border: 1rpx solid #fecaca; border-radius: 999rpx; font-size: 28rpx; }
.unbind-btn::after { border: none; }
.section-title { font-size: 28rpx; font-weight: 600; color: #374151; margin: 8rpx 4rpx 16rpx; }
.invite-card { display: flex; align-items: center; justify-content: space-between; }
.invite-info { flex: 1; }
.invite-actions { display: flex; gap: 16rpx; }
.btn-reject, .btn-accept { font-size: 26rpx; border-radius: 999rpx; margin: 0; padding: 0 36rpx; height: 68rpx; line-height: 68rpx; }
.btn-reject { background: #fff; color: #6b7280; border: 1rpx solid #e5e7eb; }
.btn-reject::after { border: none; }
.btn-accept { background: #10b981; color: #fff; }
.btn-accept::after { border: none; }
.empty { text-align: center; padding: 160rpx 60rpx 0; }
.empty-ico { font-size: 100rpx; }
.empty-title { font-size: 34rpx; font-weight: 700; color: #374151; margin-top: 24rpx; }
.empty-desc { font-size: 26rpx; color: #9ca3af; margin-top: 16rpx; line-height: 1.6; }
.btn-market { margin-top: 30rpx; background: #10b981; color: #fff; border-radius: 999rpx; font-size: 28rpx; width: 320rpx; }
.btn-market::after { border: none; }
.bound-actions { display: flex; gap: 16rpx; margin-top: 28rpx; }
.bound-actions .btn-mini { flex: 1; }
.btn-mini { height: 68rpx; line-height: 68rpx; font-size: 26rpx; border-radius: 999rpx; margin: 0; padding: 0 28rpx; }
.btn-mini::after { border: none; }
.btn-mini.ghost { background: #fff; color: #6b7280; border: 1rpx solid #e5e7eb; }
.btn-mini:not(.ghost) { background: #10b981; color: #fff; }
.apply-card { display: flex; align-items: center; justify-content: space-between; }
.status-tag { font-size: 22rpx; padding: 4rpx 16rpx; border-radius: 999rpx; background: #f3f4f6; color: #6b7280; }
.status-tag.st-0 { background: #fff7ed; color: #c2842a; }
.status-tag.st-1 { background: #e6f7f0; color: #0e8f64; }
.status-tag.st-2 { background: #fef2f2; color: #ef4444; }
.booking-card { display: flex; align-items: center; justify-content: space-between; }
.bk-time { font-size: 28rpx; font-weight: 600; color: #1f2937; }
.bk-actions { display: flex; align-items: center; }
.rated { font-size: 22rpx; color: #f59e0b; }
</style>
