<template>
  <view class="page" v-if="info">
    <!-- 头部 -->
    <view class="hero">
      <image v-if="info.avatar" :src="info.avatar" class="avatar" mode="aspectFill" />
      <view v-else class="avatar avatar-ph">🏅</view>
      <view class="hero-meta">
        <view class="name-row">
          <text class="name">{{ info.nickname }}</text>
          <text v-if="info.auditStatus === 1" class="badge">已认证</text>
        </view>
        <view class="tags">
          <text v-for="s in tags" :key="s" class="tag">{{ s }}</text>
        </view>
        <view class="sub">
          <text v-if="info.rating">★ {{ info.rating }} · {{ info.reviewCount }} 条评价</text>
          <text v-else>暂无评价</text>
          <text class="dot">·</text>
          <text>带教 {{ info.studentCount }} / {{ info.maxStudents }}</text>
        </view>
      </view>
    </view>

    <!-- 档案 -->
    <view class="card">
      <view class="sec-title">教练档案</view>
      <view class="kv"><text class="k">从业年限</text><text class="v">{{ info.years || '—' }} 年</text></view>
      <view class="kv"><text class="k">资质证书</text><text class="v">{{ info.certNoMasked || '未公开' }}</text></view>
      <view class="intro">{{ info.intro || '教练还没有填写简介' }}</view>
    </view>

    <!-- 可约时段 -->
    <view class="card">
      <view class="sec-title">可约时段</view>
      <view v-if="!slots.length" class="empty-slot">教练暂未开放时段，可先申请绑定后沟通</view>
      <view v-for="g in grouped" :key="g.date" class="slot-group">
        <view class="slot-date">{{ g.label }}</view>
        <view class="slot-list">
          <view v-for="s in g.items" :key="s.scheduleId" class="slot"
                :class="{ disabled: !s.bookable }" @click="pickSlot(s)">
            <text class="time">{{ s.start.slice(0, 5) }}-{{ s.end.slice(0, 5) }}</text>
            <text class="remain">{{ s.bookable ? '余 ' + s.remaining : '已满' }}</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 底部操作 -->
    <view class="footer">
      <view class="footer-tip" v-if="info.boundOther">你已绑定其他教练，需先解绑</view>
      <view class="footer-tip" v-else-if="info.pendingApply">已提交申请，等待教练确认</view>
      <view class="footer-tip" v-else-if="info.full && !info.boundThis">该教练已满员</view>
      <button class="btn-main" :class="{ ghost: !primaryEnabled }" :disabled="!primaryEnabled" @click="primaryAction">
        {{ primaryText }}
      </button>
    </view>

    <!-- 申请弹层 -->
    <view v-if="applyVisible" class="mask" @click="applyVisible = false">
      <view class="sheet" @click.stop>
        <view class="sheet-title">申请成为学员</view>
        <view class="sheet-tip">说说你的目标或伤病史，教练会据此决定是否接手（≤100 字）</view>
        <textarea v-model="applyNote" class="ta" maxlength="100" placeholder="例如：想 3 个月增肌 3kg，右膝旧伤，不能深蹲过深" />
        <view class="sheet-foot">
          <button class="btn-ghost" @click="applyVisible = false">取消</button>
          <button class="btn-main" @click="submitApply">提交申请</button>
        </view>
      </view>
    </view>

    <!-- 预约弹层 -->
    <view v-if="bookVisible" class="mask" @click="bookVisible = false">
      <view class="sheet" @click.stop>
        <view class="sheet-title">预约 {{ currentSlot && currentSlot.start.slice(0, 5) }}-{{ currentSlot && currentSlot.end.slice(0, 5) }}</view>
        <view class="sheet-tip">{{ currentSlot && currentSlot.date }} · 请提前 10 分钟到场</view>
        <textarea v-model="bookNote" class="ta" maxlength="100" placeholder="留言（选填）：本次想练什么" />
        <view class="sheet-foot">
          <button class="btn-ghost" @click="bookVisible = false">取消</button>
          <button class="btn-main" @click="submitBook">确认预约</button>
        </view>
      </view>
    </view>
  </view>
</template>

<script>
import { get, post } from '../../utils/request'

export default {
  data() {
    return {
      coachId: null,
      info: null,
      slots: [],
      applyVisible: false,
      applyNote: '',
      bookVisible: false,
      bookNote: '',
      currentSlot: null
    }
  },
  onLoad(q) {
    this.coachId = Number(q.id)
    this.load()
  },
  computed: {
    tags() { return (this.info && this.info.specialties || '').split(',').filter(Boolean) },
    grouped() {
      const map = {}
      this.slots.forEach(s => {
        if (!map[s.date]) map[s.date] = []
        map[s.date].push(s)
      })
      const today = new Date(); today.setHours(0, 0, 0, 0)
      return Object.keys(map).sort().map(d => {
        const dt = new Date(d + 'T00:00:00')
        const diff = Math.round((dt - today) / 86400000)
        const week = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'][dt.getDay()]
        const label = diff === 0 ? `今天 ${d.slice(5)}` : diff === 1 ? `明天 ${d.slice(5)}` : `${d.slice(5)} ${week}`
        return { date: d, label, items: map[d] }
      })
    },
    primaryText() {
      const i = this.info
      if (!i) return '加载中'
      if (i.boundThis) return '查看我的教练'
      if (i.pendingApply) return '等待教练确认'
      if (i.boundOther) return '需先解绑当前教练'
      if (i.full) return '暂不接单'
      if (i.acceptStatus === 0) return '暂不接单'
      return '申请成为学员'
    },
    primaryEnabled() {
      const i = this.info
      if (!i) return false
      if (i.boundThis) return true
      if (i.pendingApply || i.boundOther) return false
      return !i.full && i.acceptStatus === 1
    }
  },
  methods: {
    async load() {
      this.info = await get('/coach-market/' + this.coachId)
      try { this.slots = await get(`/coach-market/${this.coachId}/schedule`) } catch (e) { this.slots = [] }
    },
    primaryAction() {
      if (this.info.boundThis) return uni.navigateTo({ url: '/pages/coach/binding' })
      this.applyVisible = true
    },
    async submitApply() {
      await post('/coach-market/apply', { coachId: this.coachId, note: this.applyNote })
      this.applyVisible = false
      uni.showToast({ title: '申请已提交', icon: 'success' })
      this.load()
    },
    pickSlot(s) {
      if (!s.bookable) return
      if (!this.info.boundThis) {
        return uni.showModal({
          title: '需先绑定教练',
          content: '预约需要先成为该教练的学员，是否现在申请？',
          confirmText: '去申请',
          success: (r) => { if (r.confirm) this.applyVisible = true }
        })
      }
      this.currentSlot = s
      this.bookNote = ''
      this.bookVisible = true
    },
    async submitBook() {
      await post('/coach-market/booking', { scheduleId: this.currentSlot.scheduleId, note: this.bookNote })
      this.bookVisible = false
      uni.showToast({ title: '预约已提交', icon: 'success' })
      this.load()
    }
  }
}
</script>

<style>
.page { min-height: 100vh; background: #f6faf8; padding: 24rpx 24rpx 180rpx; }
.hero { display: flex; gap: 24rpx; background: #fff; border-radius: 28rpx; padding: 30rpx; box-shadow: 0 6rpx 20rpx rgba(16,185,129,0.06); }
.avatar { width: 120rpx; height: 120rpx; border-radius: 50%; background: #e6f7f0; flex: none; }
.avatar-ph { display: flex; align-items: center; justify-content: center; font-size: 56rpx; }
.name-row { display: flex; align-items: center; gap: 12rpx; }
.name { font-size: 36rpx; font-weight: 700; color: #1f2937; }
.badge { background: #e6f7f0; color: #0e8f64; font-size: 21rpx; padding: 3rpx 14rpx; border-radius: 999rpx; }
.tags { margin-top: 12rpx; display: flex; gap: 10rpx; flex-wrap: wrap; }
.tag { background: #f0fdf7; color: #0e8f64; font-size: 22rpx; padding: 4rpx 16rpx; border-radius: 999rpx; border: 1rpx solid #d1fae5; }
.sub { margin-top: 12rpx; font-size: 24rpx; color: #9ca3af; }
.dot { margin: 0 10rpx; }
.card { background: #fff; border-radius: 24rpx; padding: 26rpx; margin-top: 22rpx; }
.sec-title { font-size: 28rpx; font-weight: 700; color: #374151; margin-bottom: 18rpx; }
.kv { display: flex; font-size: 26rpx; margin-bottom: 12rpx; }
.k { width: 150rpx; color: #9ca3af; }
.v { color: #374151; flex: 1; }
.intro { margin-top: 10rpx; font-size: 26rpx; color: #6b7280; line-height: 1.7; }
.empty-slot { font-size: 25rpx; color: #9ca3af; padding: 10rpx 0; }
.slot-group { margin-top: 12rpx; }
.slot-date { font-size: 24rpx; color: #6b7280; margin-bottom: 10rpx; }
.slot-list { display: flex; flex-wrap: wrap; gap: 14rpx; }
.slot { width: 220rpx; border: 1rpx solid #d1fae5; background: #f0fdf7; border-radius: 16rpx; padding: 14rpx; text-align: center; }
.slot.disabled { border-color: #e5e7eb; background: #f9fafb; }
.time { display: block; font-size: 25rpx; color: #0e8f64; font-weight: 600; }
.slot.disabled .time { color: #9ca3af; }
.remain { display: block; font-size: 21rpx; color: #6b7280; margin-top: 4rpx; }
.footer { position: fixed; left: 0; right: 0; bottom: 0; background: #fff; padding: 18rpx 24rpx 28rpx; box-shadow: 0 -6rpx 20rpx rgba(0,0,0,0.04); }
.footer-tip { font-size: 23rpx; color: #f59e0b; text-align: center; margin-bottom: 10rpx; }
.btn-main { background: #10b981; color: #fff; border-radius: 999rpx; font-size: 30rpx; height: 86rpx; line-height: 86rpx; }
.btn-main::after { border: none; }
.btn-main.ghost { background: #d1fae5; color: #0e8f64; }
.btn-ghost { background: #fff; color: #6b7280; border: 1rpx solid #e5e7eb; border-radius: 999rpx; font-size: 27rpx; }
.btn-ghost::after { border: none; }
.mask { position: fixed; inset: 0; background: rgba(0,0,0,0.45); z-index: 20; display: flex; align-items: flex-end; }
.sheet { background: #fff; width: 100%; border-radius: 28rpx 28rpx 0 0; padding: 32rpx; }
.sheet-title { font-size: 32rpx; font-weight: 700; color: #1f2937; }
.sheet-tip { font-size: 24rpx; color: #9ca3af; margin: 12rpx 0 18rpx; line-height: 1.6; }
.ta { width: 100%; height: 160rpx; background: #f9fafb; border-radius: 16rpx; padding: 18rpx; font-size: 26rpx; box-sizing: border-box; }
.sheet-foot { display: flex; gap: 18rpx; margin-top: 24rpx; }
.sheet-foot button { flex: 1; height: 84rpx; line-height: 84rpx; }
</style>
