<template>
  <view class="home">
    <!-- 自定义导航占位：状态栏 + 胶囊行，避免内容被遮挡 -->
    <view :style="{ height: navSpace + 'px' }"></view>

    <!-- ===== 顶部：问候 + 头像 ===== -->
    <view class="topbar">
      <view class="hello">
        <view class="hello-date">{{ dateText }}</view>
        <view class="hello-name">{{ greetWord }}，{{ user.nickname || '健身者' }}</view>
      </view>
      <view class="avatar" @click="go('/pages/mine/index')">{{ avatarText(user.nickname) }}</view>
    </view>

    <!-- ===== 搜索 + 消息 ===== -->
    <view class="searchrow">
      <view class="search" @click="go('/pages/search/index')">
        <text class="search-ico">🔍</text>
        <text class="search-ph">搜索食物 / 课程 / 知识库</text>
      </view>
      <view class="msg-btn" @click="go('/pages/mine/notifications')">
        <text class="msg-ico">🔔</text>
        <view v-if="hasNotice" class="msg-dot"></view>
      </view>
    </view>

    <!-- ===== 公告（行内跑马灯） ===== -->
    <view v-if="noticeText" class="notice" @click="go('/pages/mine/notifications')">
      <text class="notice-ico">📣</text>
      <view class="notice-track">
        <view v-if="noticeScroll" class="marquee">
          <text class="notice-text">{{ noticeText }}</text>
          <text class="notice-text">{{ noticeText }}</text>
        </view>
        <text v-else class="notice-text">{{ noticeText }}</text>
      </view>
      <text class="notice-more">›</text>
    </view>

    <!-- ===== 轮播：打卡 / 教练 / AI ===== -->
    <swiper
      class="carousel"
      :autoplay="true"
      :interval="4200"
      :duration="450"
      circular
      @change="onSlideChange"
    >
      <!-- 卡一：打卡 -->
      <swiper-item>
        <view class="slide slide-checkin">
          <view class="s-top">
            <text class="s-eyebrow">连续打卡</text>
            <text class="s-date">{{ shortDate }}</text>
          </view>
          <view class="s-main">
            <view>
              <view class="s-num">{{ checkin.streak || 0 }}<text class="s-num-unit">天</text></view>
              <view class="s-num-sub">{{ checked ? '今天已完成，明天见' : '今天还没开始，练 10 分钟也算数' }}</view>
            </view>
          </view>
          <view class="s-foot">
            <view class="s-stats">
              <text>摄入 <text class="s-strong">{{ summary.totalCalorie || 0 }}</text>/{{ summary.targetCalorie || 0 }} kcal</text>
              <text>本周 <text class="s-strong">{{ weekCount }}</text>/5 次</text>
            </view>
            <button class="s-btn btn-mint" :class="{ done: checked }" @click.stop="doCheckIn">
              {{ checked ? '已完成 ✓' : '立即打卡' }}
            </button>
          </view>
        </view>
      </swiper-item>

      <!-- 卡二：我的教练 -->
      <swiper-item>
        <view class="slide slide-coach">
          <view class="s-top">
            <text class="s-eyebrow">我的教练</text>
            <text class="s-date">{{ coach.bound ? '已绑定' : '未绑定' }}</text>
          </view>
          <view class="coach-row">
            <view class="coach-ava">{{ coach.bound ? (coach.name || '教').slice(0, 1) : '?' }}</view>
            <view class="coach-info">
              <view class="coach-name">{{ coach.bound ? coach.name : '还没有绑定教练' }}</view>
              <view class="coach-sub">
                {{ coach.bound ? (coach.groupName || '专属指导') : '绑定后可获得动作纠正与训练复盘' }}
              </view>
            </view>
          </view>
          <text class="coach-quote">{{ coachQuote }}</text>
          <view class="s-foot">
            <text class="s-hint">{{ coach.bound ? '点击进入沟通' : '邀请码由教练发起' }}</text>
            <button class="s-btn btn-amber" @click.stop="goCoach">
              {{ coach.bound ? '去沟通' : '去绑定' }}
            </button>
          </view>
        </view>
      </swiper-item>

      <!-- 卡三：AI 私教 -->
      <swiper-item>
        <view class="slide slide-ai">
          <view class="s-top">
            <text class="s-eyebrow">AI 私教</text>
            <text class="s-date">今日建议</text>
          </view>
          <view class="ai-title">{{ aiCard.title }}</view>
          <text class="ai-say">{{ aiCard.say }}</text>
          <view class="ai-chips">
            <text v-for="c in aiCard.chips" :key="c" class="ai-chip">{{ c }}</text>
          </view>
          <view class="s-foot">
            <text class="s-hint">{{ aiCard.hint }}</text>
            <button class="s-btn btn-violet" @click.stop="goAi">和 AI 聊聊</button>
          </view>
        </view>
      </swiper-item>
    </swiper>
    <view class="dots">
      <view v-for="(d, i) in 3" :key="i" class="dot" :class="{ on: slide === i }" @click="slide = i"></view>
    </view>

    <!-- ===== 八宫格 ===== -->
    <view class="grid-card">
      <view class="grid-item" @click="go('/pages/health/checkin')">
        <view class="tile t-mint">🔥</view><text class="grid-label">打卡</text>
      </view>
      <view class="grid-item" @click="go('/pages/diet/index')">
        <view class="tile t-amber">🥗</view><text class="grid-label">饮食</text>
      </view>
      <view class="grid-item" @click="go('/pages/health/index')">
        <view class="tile t-sky">📈</view><text class="grid-label">健康</text>
      </view>
      <view class="grid-item" @click="go('/pages/plan/list')">
        <view class="tile t-violet">🎯</view><text class="grid-label">计划</text>
      </view>
      <view class="grid-item" @click="go('/pages/ai/chat')">
        <view class="tile t-ink">🤖</view><text class="grid-label">AI 私教</text>
      </view>
      <view class="grid-item" @click="go('/pages/coach/binding')">
        <view class="tile t-rose">🏅</view><text class="grid-label">我的教练</text>
      </view>
      <view class="grid-item" @click="go('/pages/action/index')">
        <view class="tile t-mint">🏋️</view><text class="grid-label">动作库</text>
      </view>
      <view class="grid-item" @click="go('/pages/knowledge/list')">
        <view class="tile t-slate">📚</view><text class="grid-label">知识库</text>
      </view>
    </view>

    <!-- ===== 推荐计划 ===== -->
    <view class="sec-head">
      <text class="sec-title">推荐计划</text>
      <text class="sec-more" @click="go('/pages/plan/recommend')">更多 ›</text>
    </view>
    <view class="card-list">
      <view v-for="p in plans" :key="p.id" class="rcard" @click="clickPlan(p)">
        <view class="cover cv-plan">
          <image v-if="p.cover" class="cover-img" :src="fullUrl(p.cover)" mode="aspectFill" lazy-load />
          <text v-else class="cover-ico">🎯</text>
          <text class="badge">官方精品</text>
        </view>
        <view class="rc-body">
          <view class="rc-title">{{ p.name }}</view>
          <view class="rc-sub">{{ p.cycle || '周期训练计划' }}</view>
          <view v-if="(p.reasons || []).length" class="rc-tags">
            <text v-for="r in (p.reasons || []).slice(0, 2)" :key="r">{{ r }}</text>
          </view>
        </view>
      </view>
      <view v-if="!plans.length" class="empty-line">暂无推荐计划</view>
    </view>

    <!-- ===== 推荐食谱 ===== -->
    <view class="sec-head">
      <text class="sec-title">推荐食谱</text>
      <text class="sec-more" @click="go('/pages/recipe/list')">更多 ›</text>
    </view>
    <view class="card-list">
      <view v-for="r in recipes" :key="r.id" class="rcard" @click="clickRecipe(r)">
        <view class="cover cv-recipe">
          <image v-if="r.cover" class="cover-img" :src="fullUrl(r.cover)" mode="aspectFill" lazy-load />
          <text v-else class="cover-ico">🥗</text>
          <text class="badge">营养精选</text>
        </view>
        <view class="rc-body">
          <view class="rc-title">{{ r.name }}</view>
          <view class="rc-sub">{{ r.calorie }} 千卡 · 营养食谱</view>
        </view>
      </view>
      <view v-if="!recipes.length" class="empty-line">暂无推荐食谱</view>
    </view>

    <!-- ===== 推荐课程 ===== -->
    <view class="sec-head">
      <text class="sec-title">推荐课程</text>
      <text class="sec-more" @click="go('/pages/recommend/index')">更多 ›</text>
    </view>
    <view class="card-list">
      <view v-for="c in courses" :key="c.id" class="rcard" @click="clickCourse(c)">
        <view class="cover cv-course">
          <image v-if="c.cover" class="cover-img" :src="fullUrl(c.cover)" mode="aspectFill" lazy-load />
          <text v-else class="cover-ico">🏋️</text>
          <text class="badge">热门课程</text>
        </view>
        <view class="rc-body">
          <view class="rc-title">{{ c.name }}</view>
          <view class="rc-sub">{{ c.category || '综合' }} · {{ c.duration || 0 }} 分钟 · {{ diffText(c.difficulty) }}</view>
        </view>
      </view>
      <view v-if="!courses.length" class="empty-line">暂无推荐课程</view>
    </view>
  </view>
</template>

<script>
import { get, post } from '../../utils/request'
import { getUserInfo, goalText, levelText, avatarText, fmtDate, diffText } from '../../utils/index'
import { fullUrl } from '../../utils/config'

const WEEK_LABEL = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']

export default {
  data() {
    return {
      navSpace: 64,
      user: {},
      plans: [],
      recipes: [],
      courses: [],
      notices: [],
      summary: {},
      checkin: {},
      coach: { bound: false, name: '', groupName: '' },
      coachMessages: [],
      checked: false,
      slide: 0
    }
  },
  computed: {
    dateText() {
      const d = new Date()
      return `${d.getMonth() + 1}月${d.getDate()}日 · ${WEEK_LABEL[d.getDay()]}`
    },
    shortDate() {
      const d = new Date()
      const mm = String(d.getMonth() + 1).padStart(2, '0')
      const dd = String(d.getDate()).padStart(2, '0')
      return `${mm}.${dd} ${WEEK_LABEL[d.getDay()]}`
    },
    greetWord() {
      const h = new Date().getHours()
      if (h < 5) return '凌晨好'
      if (h < 11) return '早上好'
      if (h < 13) return '中午好'
      if (h < 18) return '下午好'
      return '晚上好'
    },
    hasNotice() {
      return this.notices.length > 0
    },
    noticeText() {
      return this.notices.length ? this.notices[0].title : ''
    },
    noticeScroll() {
      return this.noticeText.length > 22
    },
    weekCount() {
      const dates = this.checkin.checkDates || []
      const now = new Date()
      let count = 0
      for (let i = 0; i < 7; i++) {
        const d = new Date(now.getTime() - i * 86400000)
        const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
        if (dates.includes(key)) count++
      }
      return count
    },
    coachQuote() {
      if (!this.coach.bound) {
        return '绑定教练后，训练计划、动作纠正和复盘建议都会出现在这里。'
      }
      const last = this.coachMessages.length
        ? this.coachMessages[this.coachMessages.length - 1]
        : null
      return last && last.content ? `“${last.content}”` : '教练还没有留言，去打个招呼吧。'
    },
    aiCard() {
      const c = this.courses[0]
      const title = c ? c.name : '20 分钟核心唤醒'
      const done = this.checked
      const streak = this.checkin.streak || 0
      const say = c
        ? `${done ? `今天已完成打卡（连续 ${streak} 天），` : '今天还没开始，'}建议来一节「${c.name}」，${c.duration || 20} 分钟，${c.category || '综合'}训练。`
        : '还没有推荐课程，和 AI 说说你的目标、器械和时间，它会为你定制一节。'
      const chips = c
        ? [c.category || '综合', `${c.duration || 20} 分钟`, diffText(c.difficulty)].filter(Boolean)
        : ['增肌', '减脂', '塑形']
      const goal = goalText(this.user.goal)
      const level = levelText(this.user.level)
      const hint = goal || level ? `按「${goal || '通用'} · ${level || '入门'}」生成` : '按你的目标生成'
      return { title, say, chips, hint }
    }
  },
  onLoad() {
    this.initNav()
  },
  onShow() {
    if (this.$mp && this.getTabBar && this.getTabBar()) {
      this.getTabBar().init(0)
    }
    this.user = getUserInfo()
    this.load()
  },
  methods: {
    diffText,
    avatarText,
    fullUrl,
    initNav() {
      const info = uni.getWindowInfo ? uni.getWindowInfo() : uni.getSystemInfoSync()
      const statusBar = info.statusBarHeight || 20
      let navH = 44
      try {
        const capsule = uni.getMenuButtonBoundingClientRect()
        if (capsule && capsule.height) {
          navH = (capsule.top - statusBar) * 2 + capsule.height
        }
      } catch (e) {}
      this.navSpace = statusBar + navH
    },
    async load() {
      try {
        this.plans = await get('/recommend/plan', { limit: 3 })
      } catch (e) {}
      try {
        this.recipes = await get('/recommend/recipe', { limit: 3 })
      } catch (e) {}
      try {
        this.courses = await get('/recommend/course', { limit: 3 })
      } catch (e) {}
      try {
        const data = await get('/article', { type: 3, page: 1, pageSize: 5 })
        this.notices = data.list || []
      } catch (e) {}
      try {
        this.summary = await get('/diet/summary')
      } catch (e) {}
      try {
        this.checkin = await get('/health/checkin')
        const today = fmtDate(new Date().toISOString())
        this.checked = (this.checkin.checkDates || []).includes(today)
      } catch (e) {}
      try {
        const data = await get('/coach/mine/binding')
        this.coach = {
          bound: !!data.bound,
          name: data.bound ? data.bound.coachName : '',
          groupName: data.bound ? data.bound.groupName : ''
        }
        if (this.coach.bound) {
          try {
            const msgs = await get('/coach/mine/message')
            this.coachMessages = Array.isArray(msgs) ? msgs : []
          } catch (e) {}
        }
      } catch (e) {}
    },
    onSlideChange(e) {
      this.slide = e.detail.current
    },
    async doCheckIn() {
      if (this.checked) {
        uni.showToast({ title: '今天已经打卡啦', icon: 'none' })
        return
      }
      try {
        await post('/health/checkin', { duration: 30, calorie: 200 })
        this.checked = true
        uni.showToast({ title: '打卡成功！', icon: 'success' })
        this.load()
      } catch (e) { /* 已提示 */ }
    },
    go(url) {
      const TABS = ['/pages/home/index', '/pages/course/index', '/pages/community/index', '/pages/mine/index']
      if (TABS.includes(url)) uni.switchTab({ url })
      else uni.navigateTo({ url })
    },
    goCoach() {
      this.go(this.coach.bound ? '/pages/coach/chat' : '/pages/coach/binding')
    },
    goAi() {
      const c = this.courses[0]
      const topic = c
        ? `帮我按「${c.name}」安排一次训练`
        : '帮我安排一次 20 分钟的核心训练'
      uni.navigateTo({ url: '/pages/ai/chat?topic=' + encodeURIComponent(topic) })
    },
    clickPlan(p) {
      post('/recommend/feedback', { type: 1, targetId: p.id, action: 'click' }).catch(() => {})
      this.go('/pages/plan/detail?id=' + p.id)
    },
    clickRecipe(r) {
      post('/recommend/feedback', { type: 2, targetId: r.id, action: 'click' }).catch(() => {})
      this.go('/pages/recipe/detail?id=' + r.id)
    },
    clickCourse(c) {
      post('/recommend/feedback', { type: 3, targetId: c.id, action: 'click' }).catch(() => {})
      this.go('/pages/course/detail?id=' + c.id)
    }
  }
}
</script>

<style>
/* ================= 设计 token（390px 稿 ×2 = rpx） ================= */
.home {
  --ink: #0e211b;
  --ink-2: #3c4a44;
  --muted: #8b968f;
  --bg: #f4f6f4;
  --brand: #10b981;
  --mint: #2fe3a2;
  --amber: #f2a85c;
  --violet: #9e92ff;
  background: var(--bg);
  min-height: 100vh;
  padding: 0 32rpx 200rpx;
  box-sizing: border-box;
  color: var(--ink);
}
.home view,
.home text,
.home button {
  box-sizing: border-box;
}

/* ---------- 顶部问候 ---------- */
.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20rpx;
  padding: 12rpx 4rpx 28rpx;
}
.hello {
  flex: 1;
  min-width: 0;
}
.hello-date {
  font-size: 23rpx;
  color: var(--muted);
  letter-spacing: 0.8rpx;
}
.hello-name {
  font-size: 46rpx;
  font-weight: 800;
  margin-top: 6rpx;
  letter-spacing: -0.5rpx;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.avatar {
  width: 88rpx;
  height: 88rpx;
  border-radius: 50%;
  flex: none;
  background: linear-gradient(140deg, #137a58, #0c3b2b);
  color: #eafff6;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 34rpx;
  font-weight: 700;
  box-shadow: 0 12rpx 28rpx -12rpx rgba(12, 59, 43, 0.6);
}

/* ---------- 搜索 + 消息 ---------- */
.searchrow {
  display: flex;
  align-items: center;
  gap: 16rpx;
}
.search {
  flex: 1;
  display: flex;
  align-items: center;
  gap: 16rpx;
  height: 84rpx;
  padding: 0 32rpx;
  border-radius: 999rpx;
  background: #fff;
  border: 1rpx solid rgba(14, 33, 27, 0.055);
}
.search-ico {
  font-size: 28rpx;
}
.search-ph {
  font-size: 27rpx;
  color: var(--muted);
}
.msg-btn {
  position: relative;
  width: 84rpx;
  height: 84rpx;
  flex: none;
  border-radius: 50%;
  background: #fff;
  border: 1rpx solid rgba(14, 33, 27, 0.055);
  display: flex;
  align-items: center;
  justify-content: center;
}
.msg-ico {
  font-size: 32rpx;
}
.msg-dot {
  position: absolute;
  top: 18rpx;
  right: 20rpx;
  width: 14rpx;
  height: 14rpx;
  border-radius: 50%;
  background: #f05252;
  border: 3rpx solid #fff;
}

/* ---------- 公告 ---------- */
.notice {
  display: flex;
  align-items: center;
  gap: 14rpx;
  margin: 18rpx 4rpx 0;
  height: 40rpx;
  overflow: hidden;
}
.notice-ico {
  flex: none;
  font-size: 24rpx;
}
.notice-track {
  flex: 1;
  overflow: hidden;
  height: 40rpx;
  position: relative;
}
.marquee {
  display: inline-flex;
  white-space: nowrap;
  animation: marquee 18s linear infinite;
}
.notice-text {
  font-size: 23rpx;
  color: var(--muted);
  line-height: 40rpx;
  padding-right: 80rpx;
}
.notice-more {
  flex: none;
  font-size: 22rpx;
  color: #b7c0ba;
}
@keyframes marquee {
  from { transform: translateX(0); }
  to { transform: translateX(-50%); }
}

/* ---------- 轮播 ---------- */
.carousel {
  width: 100%;
  margin-top: 28rpx;
  height: 392rpx;
  border-radius: 52rpx;
  overflow: hidden;
}
.slide {
  height: 392rpx;
  border-radius: 52rpx;
  padding: 36rpx 40rpx;
  display: flex;
  flex-direction: column;
  position: relative;
  overflow: hidden;
  color: #fff;
  box-sizing: border-box;
}
.slide::after {
  content: '';
  position: absolute;
  width: 440rpx;
  height: 440rpx;
  border-radius: 50%;
  right: -140rpx;
  top: -180rpx;
  background: rgba(255, 255, 255, 0.07);
}
.s-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  position: relative;
  z-index: 1;
}
.s-eyebrow {
  font-size: 22rpx;
  font-weight: 600;
  letter-spacing: 2.4rpx;
}
.s-date {
  font-size: 22rpx;
  opacity: 0.45;
}

.slide-checkin {
  background: linear-gradient(150deg, #12503f 0%, #0b2c21 58%, #081d16 100%);
}
.slide-checkin .s-eyebrow { color: var(--mint); }
.s-main {
  margin-top: auto;
  position: relative;
  z-index: 1;
}
.s-num {
  font-size: 92rpx;
  font-weight: 800;
  line-height: 0.9;
  letter-spacing: -3rpx;
}
.s-num-unit {
  font-size: 24rpx;
  font-weight: 500;
  opacity: 0.6;
  margin-left: 10rpx;
}
.s-num-sub {
  font-size: 23rpx;
  opacity: 0.5;
  margin-top: 16rpx;
}
.s-foot {
  position: relative;
  z-index: 1;
  margin-top: 28rpx;
  padding-top: 24rpx;
  border-top: 1rpx solid rgba(255, 255, 255, 0.13);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
}
.s-stats {
  display: flex;
  gap: 24rpx;
  font-size: 22rpx;
  opacity: 0.55;
  flex: 1;
  min-width: 0;
  overflow: hidden;
  white-space: nowrap;
}
.s-strong {
  font-weight: 700;
  opacity: 1;
}
.s-btn {
  flex: none;
  border: none;
  border-radius: 999rpx;
  padding: 0 34rpx;
  height: 64rpx;
  line-height: 64rpx;
  font-size: 25rpx;
  font-weight: 700;
  margin: 0;
}
.s-btn::after { border: none; }
.btn-mint {
  background: var(--mint);
  color: #06291d;
  box-shadow: 0 12rpx 32rpx -16rpx rgba(47, 227, 162, 0.9);
}
.btn-mint.done {
  background: rgba(255, 255, 255, 0.16);
  color: #eaf7f0;
  box-shadow: none;
}

.slide-coach {
  background: linear-gradient(150deg, #3a291d 0%, #241811 60%, #1a110c 100%);
}
.slide-coach .s-eyebrow { color: var(--amber); }
.coach-row {
  display: flex;
  align-items: center;
  gap: 22rpx;
  margin-top: 28rpx;
  position: relative;
  z-index: 1;
}
.coach-ava {
  width: 84rpx;
  height: 84rpx;
  border-radius: 50%;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(145deg, #f5c48c, #d9823b);
  color: #2a1a0e;
  font-size: 30rpx;
  font-weight: 800;
}
.coach-info { min-width: 0; }
.coach-name {
  font-size: 30rpx;
  font-weight: 700;
}
.coach-sub {
  font-size: 22rpx;
  opacity: 0.5;
  margin-top: 6rpx;
}
.coach-quote {
  margin-top: 20rpx;
  font-size: 24rpx;
  line-height: 1.6;
  opacity: 0.78;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  position: relative;
  z-index: 1;
}
.s-hint {
  font-size: 22rpx;
  opacity: 0.45;
}
.btn-amber {
  background: var(--amber);
  color: #2a1a0e;
}

.slide-ai {
  background: linear-gradient(150deg, #242150 0%, #141330 60%, #0c0b1e 100%);
}
.slide-ai .s-eyebrow { color: var(--violet); }
.ai-title {
  font-size: 40rpx;
  font-weight: 800;
  margin-top: 24rpx;
  position: relative;
  z-index: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.ai-say {
  font-size: 24rpx;
  line-height: 1.55;
  opacity: 0.62;
  margin-top: 10rpx;
  position: relative;
  z-index: 1;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.ai-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
  margin-top: 16rpx;
  position: relative;
  z-index: 1;
}
.ai-chip {
  font-size: 21rpx;
  padding: 8rpx 18rpx;
  border-radius: 14rpx;
  background: rgba(158, 146, 255, 0.14);
  color: #d7d2ff;
  border: 1rpx solid rgba(158, 146, 255, 0.2);
}
.btn-violet {
  background: var(--violet);
  color: #141330;
}

/* 指示点 */
.dots {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10rpx;
  margin-top: 22rpx;
}
.dot {
  width: 10rpx;
  height: 10rpx;
  border-radius: 999rpx;
  background: #cfd8d2;
  transition: width 0.3s, background 0.3s;
}
.dot.on {
  width: 32rpx;
  background: var(--ink);
}

/* ---------- 八宫格 ---------- */
.grid-card {
  margin-top: 32rpx;
  background: #fff;
  border-radius: 48rpx;
  padding: 36rpx 12rpx 32rpx;
  box-sizing: border-box;
  display: flex;
  flex-wrap: wrap;
  box-shadow: 0 2rpx 4rpx rgba(14, 33, 27, 0.035);
}
.grid-item {
  width: 25%;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 16rpx;
  margin-bottom: 32rpx;
}
.grid-item:nth-last-child(-n + 4) {
  margin-bottom: 0;
}
.tile {
  width: 92rpx;
  height: 92rpx;
  border-radius: 30rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 40rpx;
}
.grid-item:active .tile {
  transform: scale(0.93);
}
.grid-label {
  font-size: 23rpx;
  color: var(--ink-2);
}
.t-mint { background: #e7f7f0; }
.t-amber { background: #fdf2e4; }
.t-sky { background: #e9f1fb; }
.t-violet { background: #efedfb; }
.t-rose { background: #fcedf0; }
.t-slate { background: #edf1ee; }
.t-ink { background: #142a22; }

/* ---------- 推荐区 ---------- */
.sec-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin: 52rpx 4rpx 22rpx;
}
.sec-title {
  font-size: 33rpx;
  font-weight: 800;
  letter-spacing: -0.4rpx;
}
.sec-more {
  font-size: 23rpx;
  color: var(--muted);
}
.card-list {
  display: flex;
  flex-direction: column;
  gap: 20rpx;
}
.rcard {
  display: flex;
  gap: 24rpx;
  background: #fff;
  border-radius: 36rpx;
  padding: 20rpx;
  box-shadow: 0 2rpx 4rpx rgba(14, 33, 27, 0.035);
}
.cover {
  position: relative;
  width: 184rpx;
  height: 148rpx;
  border-radius: 26rpx;
  flex: none;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
}
.cover-img {
  position: absolute;
  left: 0;
  top: 0;
  width: 100%;
  height: 100%;
}
.cover-ico {
  font-size: 56rpx;
}
.badge {
  position: absolute;
  left: 0;
  top: 0;
  z-index: 2;
  font-size: 18rpx;
  padding: 6rpx 14rpx;
  border-radius: 26rpx 0 18rpx 0;
  background: rgba(10, 26, 20, 0.6);
  color: #fff;
}
.cv-plan { background: linear-gradient(150deg, #17896a, #0b3a2b); }
.cv-recipe { background: linear-gradient(150deg, #d9894a, #8a4a1f); }
.cv-course { background: linear-gradient(150deg, #3c6fc4, #1b2e52); }
.rc-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 10rpx;
}
.rc-title {
  font-size: 29rpx;
  font-weight: 700;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.rc-sub {
  font-size: 23rpx;
  color: var(--muted);
}
.rc-tags {
  display: flex;
  gap: 10rpx;
  flex-wrap: wrap;
}
.rc-tags text {
  font-size: 20rpx;
  padding: 6rpx 14rpx;
  border-radius: 12rpx;
  background: #f1f5f2;
  color: #5b6b62;
}
.empty-line {
  font-size: 23rpx;
  color: var(--muted);
  padding: 24rpx 4rpx;
}
</style>
