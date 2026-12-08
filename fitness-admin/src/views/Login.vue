<template>
  <div class="login-shell" :data-role="role">
    <!-- 背景：两层交叉淡入淡出 -->
    <div class="bg" aria-hidden="true">
      <div class="layer" :class="{ on: front === 0 }" :style="{ backgroundImage: `url(${view.images[0]})` }"></div>
      <div class="layer" :class="{ on: front === 1 }" :style="{ backgroundImage: `url(${view.images[1] || view.images[0]})` }"></div>
      <div class="veil"></div>
    </div>

    <main class="stage">
      <!-- 左：品牌 -->
      <section class="brand">
        <div class="brand-head">
          <div class="mark" :style="{ backgroundImage: `url(${brandMark})` }" role="img" aria-label="智慧健身系统"></div>
          <div>
            <div class="wordmark">智慧健身系统</div>
            <div class="wordmark-en">Fitness Management System</div>
          </div>
        </div>

        <div class="role-block" :class="{ swap: swapping }">
          <div class="role-eyebrow" :style="{ '--mark': view.tint }">{{ view.eyebrow }}</div>
          <p class="lead">{{ view.lead }}</p>
          <div class="feats">
            <div v-for="f in view.feats" :key="f[0]" class="feat">
              <b>{{ f[0] }}</b><span>{{ f[1] }}</span>
            </div>
          </div>
        </div>

        <div class="page-foot">
          <span>v1.0</span><i></i>
          <span>毕业设计 · 教学演示环境</span><i></i>
          <span>Spring Boot 3 + Vue 3</span>
        </div>
      </section>

      <!-- 右：登录卡 -->
      <section class="card">
        <div class="card-title">
          <h2>{{ view.cardTitle }}</h2>
          <span class="env">{{ view.env }}</span>
        </div>

        <div class="picker" ref="pickerRef">
          <button type="button" class="picker-btn" :aria-expanded="pickerOpen"
                  aria-haspopup="listbox" aria-label="登录角色" @click.stop="togglePicker">
            <span class="p-ico" :style="{ '--pick': view.tint }" v-html="ICONS[view.icon]"></span>
            <span class="p-text">{{ view.name }}</span>
            <span class="p-chev" :style="{ transform: pickerOpen ? 'rotate(180deg)' : 'none' }">
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"
                   stroke-linecap="round" stroke-linejoin="round"><path d="m5 9 7 7 7-7" /></svg>
            </span>
          </button>

          <ul class="picker-menu" :class="{ open: pickerOpen }" role="listbox" aria-label="登录角色">
            <li v-for="code in ROLES" :key="code" class="opt" role="option" tabindex="-1"
                :aria-selected="code === role" @click="pick(code)">
              <span class="o-ico" v-html="ICONS[VIEWS[code].icon]"></span>
              <span class="o-text">
                <b>{{ VIEWS[code].name }}</b>
                <span>{{ VIEWS[code].hint }}</span>
              </span>
              <span class="o-check" v-html="CHECK"></span>
            </li>
          </ul>
        </div>

        <form class="form" @submit.prevent="doLogin">
          <div class="field">
            <input v-model.trim="form.username" name="username" autocomplete="username" placeholder="账号" />
          </div>
          <div class="field">
            <input v-model="form.password" name="password" type="password" autocomplete="current-password"
                   placeholder="密码" @keyup.enter="doLogin" />
          </div>

          <div class="row-between">
            <label class="check">
              <input type="checkbox" v-model="form.remember" />
              <span class="box">
                <svg width="10" height="8" viewBox="0 0 10 8" fill="none">
                  <path d="M1 4.2 3.6 6.8 9 1.4" stroke="#F7F4EF" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" />
                </svg>
              </span>
              记住登录状态
            </label>
          </div>

          <button class="btn" type="submit" :disabled="loading">{{ loading ? '正在进入…' : view.btn }}</button>

          <div v-if="msg.text" class="msg show" :class="msg.type" role="alert" aria-live="polite">{{ msg.text }}</div>

          <div class="demo">
            <template v-if="view.demoUser">
              演示账号：<code>{{ view.demoUser }}</code> / <code>{{ view.demoPass }}</code>
            </template>
            <template v-else>
              演示账号：<code>—</code> / 密码由管理员设置
            </template>
            <div class="scope">
              <span class="dot"></span>
              <span v-html="view.scope"></span>
            </div>
          </div>
        </form>
      </section>
    </main>

    <div class="credit">背景图由 AI 生成，仅用于毕业设计演示</div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { useRouter } from 'vue-router'
import request from '../api/request'
import { useAdminStore } from '../store/admin'

import bgAdmin1 from '../assets/login/bg-admin-1.png'
import bgAdmin2 from '../assets/login/bg-admin-2.png'
import bgCoach1 from '../assets/login/bg-coach-1.png'
import bgCoach2 from '../assets/login/bg-coach-2.png'
import brandMark from '../assets/login/brand-mark.jpg'

const router = useRouter()
const store = useAdminStore()

const ROLES = ['admin', 'coach', 'editor']

const ICONS = {
  shield: '<svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3.4 5.2 6v5.3c0 4.1 3 7.4 6.8 8.4 3.8-1 6.8-4.3 6.8-8.4V6L12 3.4Z"/><path d="m9.2 11.8 2 2 3.6-3.8"/></svg>',
  whistle: '<svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="8.6" r="3.6"/><path d="M5 20c0-3.6 3.1-6 7-6s7 2.4 7 6"/></svg>',
  pen: '<svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M4.5 19.5 5.6 15 15 5.6a2.1 2.1 0 0 1 3 3L8.6 18.4l-4.1 1.1Z"/><path d="m13.4 7.2 3.4 3.4"/></svg>'
}
const CHECK = '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="m5 12.5 4.6 4.5L19 7"/></svg>'

const VIEWS = {
  admin: {
    icon: 'shield', name: '系统管理员', hint: '全站权限 · 14 个模块', tint: '#9CB9C9',
    images: [bgAdmin1, bgAdmin2],
    eyebrow: '系统管理员',
    lead: '管住内容与人，剩下的交给数据。',
    feats: [
      ['用户与成长数据', '注册、日活、打卡率、课程热度'],
      ['内容库', '课程 · 动作 · 食物 · 食谱 · 资讯'],
      ['审核与权限', '动态、评论、UGC；角色 · 菜单 · 按钮三级 RBAC']
    ],
    cardTitle: '登录管理后台', env: 'ADMIN CONSOLE', btn: '登 录',
    demoUser: 'admin', demoPass: 'admin123',
    scope: '可访问 <b>全部模块</b> · 角色 <b>SUPER_ADMIN</b>',
    target: '/workbench'
  },
  coach: {
    icon: 'whistle', name: '教练', hint: '学员 · 计划 · 监督 · 沟通', tint: '#F2A85C',
    images: [bgCoach1, bgCoach2],
    eyebrow: '教练',
    lead: '盯住学员的每一次训练，别让计划停在纸上。',
    feats: [
      ['我的学员', '绑定关系、身体数据、训练历史'],
      ['计划与监督', '布置训练计划、查看完成率、纠正动作'],
      ['沟通反馈', '课后留言、动作点评、复盘跟进']
    ],
    cardTitle: '登录教练工作台', env: 'COACH CONSOLE', btn: '登 录',
    demoUser: 'coach', demoPass: 'coach123',
    scope: '可访问 <b>4 个模块</b> · 角色 <b>COACH</b>',
    target: '/coach/workbench'
  },
  editor: {
    icon: 'pen', name: '内容编辑', hint: '课程 · 动作 · 食物 · 资讯', tint: '#C7B69C',
    images: [bgAdmin2, bgAdmin1],
    eyebrow: '内容编辑',
    lead: '内容填满了，用户才有得练。',
    feats: [
      ['课程与动作', '新建课程、编排动作、维护动作库'],
      ['食物与食谱', '食物热量库、食谱配比与营养标签'],
      ['资讯与审核', '图文发布，以及动态、评论的日常审核']
    ],
    cardTitle: '登录内容后台', env: 'EDITOR CONSOLE', btn: '登 录',
    demoUser: '', demoPass: '',
    scope: '可访问 <b>7 个模块</b> · 角色 <b>EDITOR</b>',
    target: '/course'
  }
}

const role = ref('admin')
const view = computed(() => VIEWS[role.value])
const pickerOpen = ref(false)
const pickerRef = ref(null)
const swapping = ref(false)
const loading = ref(false)
const msg = reactive({ text: '', type: '' })
const form = reactive({ username: '', password: '', remember: true })

const front = ref(0)
let timer = null
let msgTimer = null

function startCarousel() {
  clearInterval(timer)
  front.value = 0
  timer = setInterval(() => {
    if ((view.value.images[1] || view.value.images[0]) === view.value.images[0]) return
    front.value = front.value === 0 ? 1 : 0
  }, 8000)
}

function togglePicker() {
  pickerOpen.value = !pickerOpen.value
  if (pickerOpen.value) {
    nextTick(() => pickerRef.value?.querySelector('.opt[aria-selected="true"]')?.focus())
  }
}

function pick(code) {
  pickerOpen.value = false
  if (code === role.value) return
  swapping.value = true
  setTimeout(() => {
    role.value = code
    swapping.value = false
    form.username = ''
    form.password = ''
    msg.text = ''
    startCarousel()
  }, 180)
}

function showMsg(text, type) {
  msg.text = text
  msg.type = type
  clearTimeout(msgTimer)
  msgTimer = setTimeout(() => { msg.text = '' }, 6000)
}

async function doLogin() {
  msg.text = ''
  if (!form.username || !form.password) {
    showMsg('请输入账号与密码。', 'err')
    return
  }
  loading.value = true
  try {
    const data = await request.post('/admin/auth/login', {
      username: form.username,
      password: form.password,
      role: role.value
    }, { silent: true })

    localStorage.setItem('admin_token', data.token)
    localStorage.setItem('admin_nickname', data.admin.nickname || data.admin.username)
    localStorage.setItem('admin_role', data.roleCode || '')
    if (form.remember) localStorage.setItem('admin_last_user', form.username)
    else localStorage.removeItem('admin_last_user')

    const me = await request.get('/admin/auth/me')
    if (me && me.permissions) store.setPermissions(me.permissions)

    showMsg('登录成功，正在进入…', 'ok')
    setTimeout(() => router.push(data.target || VIEWS[role.value].target), 420)
  } catch (e) {
    // 越权/密码错误都以服务端文案为准
    showMsg(e?.message || '登录失败，请稍后重试。', 'err')
  } finally {
    loading.value = false
  }
}

function onClickOutside(e) {
  if (pickerRef.value && !pickerRef.value.contains(e.target)) pickerOpen.value = false
}

onMounted(() => {
  const last = localStorage.getItem('admin_last_user')
  if (last) form.username = last
  startCarousel()
  document.addEventListener('click', onClickOutside)
})

onBeforeUnmount(() => {
  clearInterval(timer)
  clearTimeout(msgTimer)
  document.removeEventListener('click', onClickOutside)
})
</script>

<style scoped>
.login-shell {
  --ink: #0c0e0f;
  --paper: #f7f4ef;
  --paper-2: #fffdfa;
  --rule: #e2dcd1;
  --text: #15181a;
  --text-2: #57544d;
  --text-3: #8b877e;
  --accent: #f2811d;
  --danger: #c4432b;
  --ok: #2f7d5a;
  --on-dark: #f2eee8;
  position: relative;
  min-height: 100vh;
  background: var(--ink);
  color: var(--on-dark);
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", "PingFang SC", "Microsoft YaHei", sans-serif;
  overflow: hidden;
}
.bg { position: fixed; inset: 0; z-index: 0; background: #07090a; }
.bg .layer {
  position: absolute; inset: 0;
  background-size: cover; background-position: center 40%; background-repeat: no-repeat;
  opacity: 0; transition: opacity 1.6s ease-in-out;
}
.bg .layer.on { opacity: 1; }
.bg .veil {
  position: absolute; inset: 0; pointer-events: none;
  background:
    linear-gradient(90deg, rgba(5,7,8,.96) 0%, rgba(5,7,8,.88) 34%, rgba(5,7,8,.58) 66%, rgba(5,7,8,.66) 100%),
    linear-gradient(180deg, rgba(5,7,8,.65) 0%, rgba(5,7,8,0) 26%, rgba(5,7,8,0) 68%, rgba(5,7,8,.78) 100%);
}

.stage {
  position: relative; z-index: 1; min-height: 100vh; max-width: 1320px; margin: 0 auto;
  display: flex; align-items: center; justify-content: space-between; gap: 72px;
  padding: 56px clamp(40px, 6vw, 108px);
  box-sizing: border-box;
}

.brand { max-width: 560px; min-width: 0; }
.brand-head { display: flex; align-items: center; gap: 14px; }
.mark {
  width: 54px; height: 54px; border-radius: 15px; flex: none;
  background-size: 112%; background-position: center;
  box-shadow: 0 12px 30px -12px rgba(0,0,0,.9), inset 0 0 0 1px rgba(255,255,255,.07);
}
.wordmark { font-size: 25px; font-weight: 700; line-height: 1.2; }
.wordmark-en { font-size: 10.5px; letter-spacing: .2em; color: rgba(242,238,232,.42); margin-top: 5px; text-transform: uppercase; }

.role-block { margin-top: 52px; transition: opacity .38s ease; }
.role-block.swap { opacity: 0; }
.role-eyebrow { display: inline-flex; align-items: center; gap: 8px; font-size: 11.5px; letter-spacing: .12em; color: var(--mark, #9cb9c9); }
.role-eyebrow::before { content: ""; width: 22px; height: 1px; background: currentColor; opacity: .7; }
.lead { margin: 16px 0 0; font-size: 31px; line-height: 1.42; font-weight: 700; letter-spacing: -.01em; }
.feats { margin: 34px 0 0; display: flex; flex-direction: column; max-width: 470px; }
.feat { padding: 15px 0; border-top: 1px solid rgba(242,238,232,.13); display: grid; grid-template-columns: 150px 1fr; gap: 14px; align-items: baseline; }
.feat:last-child { border-bottom: 1px solid rgba(242,238,232,.13); }
.feat b { font-size: 13.5px; font-weight: 600; }
.feat span { font-size: 12.5px; line-height: 1.6; color: rgba(242,238,232,.6); }

.page-foot { margin-top: 56px; font-size: 11px; color: rgba(242,238,232,.45); display: flex; gap: 14px; align-items: center; }
.page-foot i { width: 1px; height: 10px; background: rgba(242,238,232,.18); }

.card {
  width: 400px; flex: none; background: var(--paper); border-radius: 20px;
  padding: 30px 32px 24px; color: var(--text); box-sizing: border-box;
  box-shadow: 0 48px 90px -40px rgba(0,0,0,.95), 0 0 0 1px rgba(255,255,255,.05);
}
.card-title { display: flex; align-items: baseline; justify-content: space-between; margin-bottom: 22px; }
.card-title h2 { margin: 0; font-size: 20px; font-weight: 700; }
.card-title .env { font-size: 10.5px; color: var(--text-3); letter-spacing: .08em; }

.picker { position: relative; }
.picker-btn {
  width: 100%; height: 48px; padding: 0 14px; display: flex; align-items: center; gap: 10px;
  background: var(--paper-2); border: 1px solid var(--rule); border-radius: 10px;
  font-family: inherit; font-size: 14px; color: var(--text); cursor: pointer; text-align: left;
  transition: border-color .18s ease, box-shadow .18s ease;
}
.picker-btn:hover { border-color: #cfc7ba; }
.picker-btn[aria-expanded="true"] { border-color: var(--accent); box-shadow: 0 0 0 3px rgba(242,129,29,.15); }
.p-ico { display: flex; color: var(--pick, #9cb9c9); flex: none; }
.p-text { flex: 1; min-width: 0; font-weight: 600; }
.p-chev { display: flex; color: #a8a296; flex: none; transition: transform .26s ease; }

.picker-menu {
  position: absolute; left: 0; right: 0; top: calc(100% + 8px); z-index: 8;
  background: var(--paper-2); border: 1px solid var(--rule); border-radius: 12px;
  box-shadow: 0 26px 46px -22px rgba(24,20,14,.55);
  padding: 6px; margin: 0; list-style: none;
  opacity: 0; transform: translateY(-6px); pointer-events: none; visibility: hidden;
  transition: opacity .2s ease, transform .2s ease, visibility .2s;
}
.picker-menu.open { opacity: 1; transform: translateY(0); pointer-events: auto; visibility: visible; }
.opt { display: grid; grid-template-columns: auto 1fr auto; align-items: center; gap: 10px; padding: 9px 10px; border-radius: 8px; cursor: pointer; }
.opt:hover, .opt:focus-visible { background: #f1ece2; outline: none; }
.o-ico { display: flex; color: #a8a296; }
.o-text b { display: block; font-size: 13.5px; font-weight: 600; color: var(--text); }
.o-text span { display: block; font-size: 11px; color: var(--text-3); margin-top: 2px; }
.o-check { color: var(--accent); display: flex; opacity: 0; }
.opt[aria-selected="true"] .o-check { opacity: 1; }

.form { margin-top: 22px; }
.field { margin-bottom: 14px; }
.field input {
  width: 100%; height: 48px; padding: 0 16px; box-sizing: border-box;
  font-family: inherit; font-size: 14px; color: var(--text);
  background: var(--paper-2); border: 1px solid var(--rule); border-radius: 10px;
  transition: border-color .18s ease, box-shadow .18s ease;
}
.field input::placeholder { color: #9c978c; }
.field input:focus { outline: none; border-color: var(--accent); box-shadow: 0 0 0 3px rgba(242,129,29,.15); }

.row-between { display: flex; align-items: center; justify-content: space-between; margin: 6px 0 20px; }
.check { display: inline-flex; align-items: center; gap: 8px; font-size: 12.5px; color: var(--text-2); cursor: pointer; user-select: none; }
.check input { position: absolute; opacity: 0; width: 0; height: 0; }
.check .box {
  width: 16px; height: 16px; border-radius: 5px; border: 1px solid #c9c2b5; background: var(--paper-2);
  display: grid; place-items: center; transition: background .18s, border-color .18s;
}
.check .box svg { opacity: 0; transform: scale(.6); transition: opacity .16s, transform .16s; }
.check input:checked + .box { background: var(--ink); border-color: var(--ink); }
.check input:checked + .box svg { opacity: 1; transform: scale(1); }

.btn {
  width: 100%; height: 48px; border: 0; border-radius: 10px; cursor: pointer;
  font-family: inherit; font-size: 14.5px; font-weight: 700; letter-spacing: .04em;
  background: var(--accent); color: #1b1206; transition: background .18s ease, transform .12s ease;
}
.btn:hover { background: #ff922b; }
.btn:active { transform: translateY(1px); }
.btn[disabled] { opacity: .6; cursor: default; transform: none; }

.msg { margin-top: 14px; font-size: 12.5px; line-height: 1.55; padding: 9px 12px; border-radius: 8px; }
.msg.err { background: #fbede9; color: var(--danger); border: 1px solid #f2d5cc; }
.msg.ok { background: #eaf4ef; color: var(--ok); border: 1px solid #cfe6da; }

.demo { margin-top: 18px; padding-top: 14px; border-top: 1px dashed #dcd5c8; font-size: 11.5px; color: var(--text-3); line-height: 1.7; }
.demo code { font-family: ui-monospace, Consolas, monospace; font-size: 11.5px; background: #ede7dc; color: #4a463e; padding: 1px 5px; border-radius: 4px; }
.scope { margin-top: 10px; display: flex; align-items: center; gap: 6px; font-size: 11px; color: var(--text-3); }
.scope .dot { width: 5px; height: 5px; border-radius: 50%; background: var(--accent); flex: none; }

.credit { position: fixed; right: 22px; bottom: 16px; z-index: 2; font-size: 10.5px; color: rgba(242,238,232,.3); }

@media (max-width: 1180px) {
  .feats { max-width: none; }
  .feat { grid-template-columns: 1fr; gap: 4px; }
  .lead { font-size: 26px; }
}
@media (max-width: 900px) {
  .stage { flex-direction: column; justify-content: center; gap: 36px; padding: 40px 24px 56px; }
  .brand { max-width: 520px; width: 100%; }
  .feats { display: none; }
  .lead { font-size: 23px; margin-top: 12px; }
  .role-block { margin-top: 26px; }
  .page-foot { display: none; }
  .card { width: 100%; max-width: 420px; }
}
</style>
