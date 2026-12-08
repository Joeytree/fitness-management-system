<template>
  <router-view />
</template>

<script setup>
</script>

<style>
/* ============================================================
   设计 Token —— 与 admin-console-preview.html 对齐
   ============================================================ */
:root {
  /* Element Plus 主色跟随品牌色 */
  --el-color-primary: #2f6bff;
  --el-color-primary-light-3: #5c8bff;
  --el-color-primary-light-5: #8fb0ff;
  --el-color-primary-light-7: #c2d3ff;
  --el-color-primary-light-8: #dbe4ff;
  --el-color-primary-light-9: #eef3ff;
  --el-color-primary-dark-2: #1f57e6;
  --el-border-radius-base: 6px;
  --el-font-size-base: 13px;

  --brand: #2f6bff;
  --brand-hover: #1f57e6;
  --brand-soft: #eef3ff;
  --brand-soft-2: #f5f8ff;

  --nav: #1c2333;
  --nav-deep: #171d2b;
  --nav-line: rgba(255, 255, 255, .07);
  --nav-text: rgba(255, 255, 255, .64);
  --nav-dim: rgba(255, 255, 255, .32);

  --bg: #f5f6fa;
  --card: #fff;
  --line: #eef0f4;
  --line-2: #e4e8ef;

  --ink: #1f2533;
  --ink-2: #5c6474;
  --ink-3: #8f97a6;
  --ink-4: #aab1bf;

  --warn: #e8633a;
  --warn-soft: #fdf1ec;
  --ok: #12b886;
  --ok-soft: #e8f8f1;
  --amber: #f59f00;
  --amber-soft: #fff7e2;
  --violet: #7950f2;
  --violet-soft: #f1edff;

  /* 兼容旧页面变量 */
  --content-bg: var(--bg);
  --border: var(--line);
}

* { box-sizing: border-box; }
html, body, #app { height: 100%; margin: 0; padding: 0; }
body {
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", "PingFang SC", "Hiragino Sans GB", "Microsoft YaHei", sans-serif;
  background: var(--bg);
  color: var(--ink);
  font-size: 13px;
  -webkit-font-smoothing: antialiased;
}
::selection { background: rgba(47, 107, 255, .18); }

/* ============================================================
   通用容器 / 工具类（沿用各页面既有 class）
   ============================================================ */
.page-card {
  background: var(--card); border-radius: 10px; border: 1px solid var(--line);
  padding: 18px 20px;
}
.page-card + .page-card { margin-top: 14px; }
.toolbar { display: flex; align-items: center; gap: 9px; flex-wrap: wrap; margin-bottom: 14px; }
.toolbar .spacer { flex: 1; }
.muted { color: var(--ink-3); font-size: 12px; }
.hint { font-size: 11.5px; color: var(--ink-4); line-height: 1.6; }
.cell-line { line-height: 1.8; }
.form-tip { font-size: 12px; color: var(--ink-3); line-height: 1.7; }
.tag-status { font-weight: 500; }
.danger-text { color: #cc4f27; }
.pager-wrap { display: flex; justify-content: flex-end; margin-top: 14px; }

/* 统计卡（旧页面复用） */
.stat-cards { display: grid; grid-template-columns: repeat(4, 1fr); gap: 14px; margin-bottom: 14px; }
.stat-card {
  background: var(--card); border-radius: 10px; border: 1px solid var(--line);
  padding: 16px 18px; display: flex; align-items: center; gap: 14px;
}
.stat-card .ico {
  width: 42px; height: 42px; border-radius: 10px; flex: none;
  display: flex; align-items: center; justify-content: center; font-size: 20px; color: #fff;
}
.stat-card .num { font-size: 23px; font-weight: 700; line-height: 1.2; font-variant-numeric: tabular-nums; }
.stat-card .lbl { font-size: 12px; color: var(--ink-3); margin-top: 3px; }
.stat-card .trend { font-size: 11.5px; margin-top: 5px; }

.chart-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; }
.chart-box {
  background: var(--card); border-radius: 10px; border: 1px solid var(--line); padding: 16px 18px;
}
.chart-box .chart-title {
  font-size: 14px; font-weight: 600; margin-bottom: 12px;
  display: flex; align-items: center; justify-content: space-between;
}
.chart { width: 100%; height: 280px; }

.cover-thumb {
  width: 56px; height: 40px; border-radius: 5px;
  background: linear-gradient(135deg, #e6edff, #d4e0ff);
  display: flex; align-items: center; justify-content: center;
  font-size: 11px; color: var(--brand); font-weight: 600; flex: none;
}
.avatar-circle {
  width: 30px; height: 30px; border-radius: 50%; flex: none;
  display: inline-flex; align-items: center; justify-content: center;
  color: #fff; font-size: 12px; font-weight: 600;
}

/* 审核条目（旧 ReviewList 复用） */
.review-item { display: flex; gap: 13px; padding: 15px 0; border-bottom: 1px solid #f2f4f8; }
.review-item:last-child { border-bottom: none; }
.review-item .avatar-circle { width: 36px; height: 36px; font-size: 13px; }
.review-item .body { flex: 1; min-width: 0; }
.review-item .body .name { font-weight: 600; font-size: 13px; display: flex; align-items: center; gap: 7px; flex-wrap: wrap; }
.review-item .body .content { margin-top: 5px; font-size: 12.5px; color: var(--ink-2); line-height: 1.7; }
.review-item .body .meta { margin-top: 7px; font-size: 11.5px; color: var(--ink-4); display: flex; gap: 14px; align-items: center; flex-wrap: wrap; }
.review-item .actions { display: flex; align-items: center; gap: 6px; }
.thumb-imgs { display: flex; gap: 6px; margin-top: 8px; }
.thumb-imgs .ti {
  width: 64px; height: 64px; border-radius: 6px; background: #eef1f7;
  display: flex; align-items: center; justify-content: center; color: #9aa4bd; font-size: 18px;
}
.media-placeholder {
  height: 92px; border: 1px dashed #d1d9e8; border-radius: 8px; background: #fafbfe;
  display: flex; flex-direction: column; align-items: center; justify-content: center;
  color: var(--ink-4); gap: 5px; cursor: pointer; font-size: 11.5px;
}
.media-placeholder:hover { border-color: var(--brand); color: var(--brand); background: var(--brand-soft-2); }

/* 原生按钮（原型 .btn 体系，Element 按钮之外的自定义操作） */
.btn {
  display: inline-flex; align-items: center; justify-content: center; gap: 6px;
  height: 32px; padding: 0 13px; border-radius: 6px; border: 1px solid var(--line-2);
  background: #fff; color: var(--ink-2); font-size: 13px; font-family: inherit;
  cursor: pointer; white-space: nowrap; flex: none;
  transition: background .15s ease, border-color .15s ease, color .15s ease;
}
.btn:hover { background: #fafbfe; border-color: #cfd7e6; color: var(--ink); }
.btn svg { width: 14px; height: 14px; }
.btn.pri { background: var(--brand); border-color: var(--brand); color: #fff; font-weight: 500; }
.btn.pri:hover { background: var(--brand-hover); border-color: var(--brand-hover); color: #fff; }
.btn.danger { color: #cc4f27; border-color: #f0c6b6; }
.btn.danger:hover { background: var(--warn-soft); border-color: #e5a88f; }
.btn.sm { height: 26px; padding: 0 9px; font-size: 12px; border-radius: 5px; gap: 4px; }
.btn.text { border: 0; background: none; color: var(--brand); padding: 0 5px; height: 24px; }
.btn:disabled { opacity: .45; cursor: not-allowed; background: #fff; }

/* ============================================================
   Element Plus 视觉对齐（只改样式，不改业务）
   ============================================================ */
.el-button {
  height: 32px; border-radius: 6px; font-size: 13px; padding: 0 13px;
  border-color: var(--line-2); color: var(--ink-2);
}
.el-button:hover { background: #fafbfe; border-color: #cfd7e6; color: var(--ink); }
.el-button--primary {
  background: var(--brand); border-color: var(--brand); color: #fff; font-weight: 500;
}
.el-button--primary:hover, .el-button--primary:focus {
  background: var(--brand-hover); border-color: var(--brand-hover); color: #fff;
}
.el-button--primary.is-plain { background: var(--brand-soft); border-color: #c9d8ff; color: var(--brand); }
.el-button--danger { color: #cc4f27; border-color: #f0c6b6; background: #fff; }
.el-button--danger:hover { background: var(--warn-soft); border-color: #e5a88f; color: #b8431f; }
.el-button--danger.is-link, .el-button.is-link { height: auto; padding: 0 4px; }
.el-button--small { height: 26px; padding: 0 9px; font-size: 12px; border-radius: 5px; }
.el-button--large { height: 38px; font-size: 13.5px; }
.el-button.is-disabled { opacity: .45; }
.el-button + .el-button { margin-left: 6px; }

.el-input__wrapper, .el-textarea__inner, .el-select__wrapper {
  border-radius: 6px; box-shadow: 0 0 0 1px var(--line-2) inset;
  padding: 1px 10px; font-size: 13px;
  transition: box-shadow .15s ease;
}
.el-input__wrapper:hover, .el-select__wrapper:hover { box-shadow: 0 0 0 1px #cfd7e6 inset; }
.el-input__wrapper.is-focus, .el-select__wrapper.is-focused, .el-textarea__inner:focus {
  box-shadow: 0 0 0 1px var(--brand) inset, 0 0 0 3px rgba(47, 107, 255, .12);
}
.el-input__inner { height: 30px; }
.el-textarea__inner { padding: 8px 10px; line-height: 1.7; }

.el-table {
  --el-table-header-bg-color: #f7f8fa;
  --el-table-border-color: #f2f4f8;
  --el-table-row-hover-bg-color: var(--brand-soft-2);
  font-size: 13px;
}
.el-table th.el-table__cell {
  background: #f7f8fa; color: var(--ink-2); font-weight: 500; font-size: 12.5px;
  height: 42px; padding: 0;
}
.el-table td.el-table__cell { padding: 9px 0; }
.el-table .cell { padding: 0 12px; line-height: 1.5; }
.el-table--striped .el-table__body tr.el-table__row--striped td.el-table__cell { background: #fbfcfe; }
.el-table__inner-wrapper::before { background-color: var(--line); }

.el-tag {
  height: 22px; padding: 0 7px; border-radius: 4px; font-size: 11.5px; font-weight: 500;
  line-height: 20px;
}
.el-tag--small { height: 20px; padding: 0 6px; font-size: 11px; }

.el-pagination {
  --el-pagination-button-bg-color: #fff;
  --el-pagination-hover-color: var(--brand);
  gap: 6px;
}
.el-pagination .el-pager li, .el-pagination button {
  min-width: 28px; height: 28px; border-radius: 5px; border: 1px solid var(--line-2);
  font-size: 12.5px; font-weight: 400; color: var(--ink-2); background: #fff;
}
.el-pagination .el-pager li:hover, .el-pagination button:hover { border-color: #cfd7e6; color: var(--brand); }
.el-pagination .el-pager li.is-active {
  background: var(--brand); border-color: var(--brand); color: #fff; font-weight: 500;
}

.el-card { border-radius: 10px; border-color: var(--line); }
.el-dialog { border-radius: 10px; }
.el-dialog__header { padding: 17px 22px 14px; margin: 0; border-bottom: 1px solid var(--line); }
.el-dialog__title { font-size: 15.5px; font-weight: 600; }
.el-dialog__body { padding: 18px 22px; }
.el-dialog__footer { padding: 13px 22px 15px; border-top: 1px solid var(--line); }
.el-drawer__header { padding: 17px 22px 14px; margin-bottom: 0; border-bottom: 1px solid var(--line); font-size: 15px; font-weight: 600; }
.el-drawer__body { padding: 18px 22px; }

.el-tabs__item { font-size: 13.5px; height: 40px; line-height: 40px; }
.el-tabs__item.is-active { font-weight: 600; }
.el-tabs__nav-wrap::after { background-color: var(--line); }

.el-form-item__label { font-size: 12.5px; color: var(--ink-2); }
.el-descriptions__label { color: var(--ink-3) !important; font-weight: 400 !important; background: #fafbfd !important; }
.el-descriptions__body { font-size: 12.5px; }
.el-alert { border-radius: 8px; }
.el-radio-button__inner { font-size: 12.5px; height: 30px; line-height: 28px; padding: 0 14px; }
.el-radio-button:first-child .el-radio-button__inner { border-radius: 6px 0 0 6px; }
.el-radio-button:last-child .el-radio-button__inner { border-radius: 0 6px 6px 0; }
.el-radio-button__original-radio:checked + .el-radio-button__inner {
  background: var(--brand); border-color: var(--brand); box-shadow: -1px 0 0 0 var(--brand);
}
.el-dropdown-menu__item { font-size: 12.5px; }
.el-select-dropdown__item { font-size: 12.5px; }
.el-message { border-radius: 8px; font-size: 12.5px; }
.el-message-box { border-radius: 10px; }
.el-tree-node__label { font-size: 13px; }
.el-empty__description p { font-size: 12.5px; color: var(--ink-3); }

/* ============================================================
   登录页（保持原视觉）
   ============================================================ */
.login-page {
  min-height: 100vh; display: flex;
  background: linear-gradient(135deg, #1c2333 0%, #22304f 55%, #2f6bff 130%);
}
.login-brand {
  flex: 1.1; display: flex; flex-direction: column; justify-content: center;
  padding: 0 6%; color: #fff;
}
.login-brand .logo { display: flex; align-items: center; gap: 12px; margin-bottom: 28px; }
.login-brand .logo-icon {
  width: 52px; height: 52px; border-radius: 14px;
  background: linear-gradient(135deg, #4d8bff, #2f6bff);
  display: flex; align-items: center; justify-content: center;
  font-size: 26px; font-weight: 700; box-shadow: 0 8px 24px rgba(47, 107, 255, .4);
}
.login-brand h1 { font-size: 30px; margin: 0 0 6px; letter-spacing: 1px; }
.login-brand .sub { font-size: 15px; color: rgba(255, 255, 255, .72); margin-bottom: 34px; }
.login-brand .feat { display: grid; grid-template-columns: 1fr 1fr; gap: 14px 24px; }
.login-brand .feat .item { display: flex; gap: 10px; align-items: flex-start; }
.login-brand .feat .item .dot {
  width: 30px; height: 30px; border-radius: 8px; flex: none;
  background: rgba(255, 255, 255, .12); display: flex; align-items: center; justify-content: center;
}
.login-brand .feat .item b { display: block; font-size: 14px; font-weight: 600; }
.login-brand .feat .item span { font-size: 12px; color: rgba(255, 255, 255, .6); }
.login-panel { flex: 0 0 460px; display: flex; align-items: center; justify-content: center; padding: 40px 48px; }
.login-card {
  width: 100%; background: #fff; border-radius: 16px;
  padding: 40px 36px 30px; box-shadow: 0 20px 60px rgba(0, 0, 0, .22);
}
.login-card h2 { margin: 0 0 4px; font-size: 22px; }
.login-card .tip { color: var(--ink-3); font-size: 13px; margin-bottom: 26px; }
.login-card .hint {
  margin-top: 18px; padding: 10px 12px; background: #f4f7ff; border-radius: 8px;
  font-size: 12px; color: #5a6b9e; line-height: 1.7;
}
.login-card .hint code { background: #e4ecff; padding: 1px 6px; border-radius: 4px; }

@media (max-width: 1100px) {
  .stat-cards { grid-template-columns: repeat(2, 1fr); }
  .chart-grid { grid-template-columns: 1fr; }
  .login-brand { display: none; }
  .login-panel { flex: 1; }
}
</style>
