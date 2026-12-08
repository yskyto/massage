<script setup lang="ts">
// 全局壳：仅承载路由出口；登录页独立布局、业务页由 AdminLayout 提供侧栏壳。
// 全局样式（CSS 变量 + 基础 + 公共组件类）必须放在本入口组件，避免懒加载组件样式未注入导致页面无样式。
</script>

<template>
  <router-view />
</template>

<style>
:root {
  --bg: #f5f6f7;
  --card: #ffffff;
  --border: #e5e6e8;
  --text: #1f2329;
  --text-2: #646a73;
  --text-3: #86909c;
  --primary: #3370ff;
  --primary-weak: #eaf1ff;
  --sidebar-bg: #1f2329;
  --sidebar-text: #c9cdd4;
  --sidebar-active: #3370ff;
  --danger: #d54941;
  --radius: 10px;
}

* {
  margin: 0;
  padding: 0;
  box-sizing: border-box;
}

html,
body,
#app {
  height: 100%;
}

body {
  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', 'PingFang SC',
    'Hiragino Sans GB', 'Microsoft YaHei', sans-serif;
  color: var(--text);
  background: var(--bg);
}

/* ---------- 管理后台布局（AdminLayout 使用） ---------- */
.shell {
  display: flex;
  min-height: 100%;
}

.sidebar {
  width: 200px;
  flex-shrink: 0;
  background: var(--sidebar-bg);
  display: flex;
  flex-direction: column;
  min-height: 100vh;
}

.brand {
  color: #fff;
  font-weight: 600;
  font-size: 15px;
  padding: 20px 16px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
}

.menu {
  flex: 1;
  padding: 12px 8px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.menu-item {
  display: block;
  padding: 10px 12px;
  border-radius: 6px;
  color: var(--sidebar-text);
  text-decoration: none;
  font-size: 14px;
}

.menu-item:hover {
  background: rgba(255, 255, 255, 0.08);
  color: #fff;
}

.menu-item.router-link-exact-active {
  background: var(--sidebar-active);
  color: #fff;
}

.main-col {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
  height: 56px;
  background: var(--card);
  border-bottom: 1px solid var(--border);
}

.page-title {
  font-weight: 600;
  font-size: 15px;
}

.right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.who {
  font-size: 14px;
  color: var(--text-2);
}

/* ---------- 通用组件 ---------- */
.btn {
  border: 1px solid var(--border);
  background: var(--card);
  border-radius: 6px;
  padding: 8px 14px;
  font-size: 14px;
  cursor: pointer;
  color: var(--text-2);
}

.btn:hover {
  border-color: var(--primary);
  color: var(--primary);
}

.btn.primary {
  background: var(--primary);
  border-color: var(--primary);
  color: #fff;
}

.card {
  background: var(--card);
  border: 1px solid var(--border);
  border-radius: var(--radius);
  padding: 20px;
  margin-bottom: 16px;
}

.card h2 {
  font-size: 16px;
  margin-bottom: 12px;
}

.muted {
  color: var(--text-2);
  font-size: 13px;
}

.table {
  width: 100%;
  border-collapse: collapse;
  font-size: 14px;
}

.table th,
.table td {
  text-align: left;
  padding: 10px 12px;
  border-bottom: 1px solid var(--border);
}

.table th {
  color: var(--text-2);
  font-weight: 500;
  background: #fafbfc;
  font-size: 13px;
}

.table tr:hover td {
  background: #fafbfc;
}

.badge {
  display: inline-block;
  padding: 2px 8px;
  border-radius: 4px;
  font-size: 12px;
}

.badge-ok {
  background: #e8f7f0;
  color: #0fa36b;
}

.badge-off {
  background: #fdeceb;
  color: #d54941;
}

.badge-gray {
  background: #f2f3f5;
  color: var(--text-2);
}

.pager {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 12px;
  padding-top: 14px;
}

.pager button {
  border: 1px solid var(--border);
  background: var(--card);
  border-radius: 6px;
  padding: 6px 12px;
  font-size: 13px;
  cursor: pointer;
}

.pager button:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.pager .total {
  color: var(--text-2);
  font-size: 13px;
}

.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 14px;
}

.toolbar input {
  width: 240px;
  padding: 8px 12px;
  border: 1px solid var(--border);
  border-radius: 6px;
  font-size: 14px;
  outline: none;
}

.toolbar input:focus {
  border-color: var(--primary);
}
</style>
