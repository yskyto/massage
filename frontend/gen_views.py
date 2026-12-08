# -*- coding: utf-8 -*-
# 四端布局 + 占位视图批量生成（用 replace 占位符，避免花括号转义）
import os

ROOT = r"D:\豆包\massage\frontend\src\views"

LAYOUT_TMPL = """<script setup lang="ts">
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()

const navs = __NAVS__
</script>

<template>
  <div class="layout">
    <aside class="side">
      <div class="side-title">__TITLE__</div>
      <nav>
        <a v-for="n in navs" :key="n.path" :class="{ active: route.path.startsWith(n.path) }"
           @click="router.push(n.path)">{{ n.label }}</a>
      </nav>
    </aside>
    <main class="content">
      <router-view />
    </main>
  </div>
</template>

<style scoped>
.layout {
  display: flex;
  gap: 16px;
  min-height: calc(100vh - 160px);
}

.side {
  width: 200px;
  background: #fff;
  border: 1px solid #e5e6e8;
  border-radius: 8px;
  padding: 16px 0;
  height: fit-content;
}

.side-title {
  padding: 0 16px 12px;
  font-weight: 600;
  border-bottom: 1px solid #f0f1f2;
  margin-bottom: 8px;
}

.side nav a {
  display: block;
  padding: 10px 16px;
  color: #4e5969;
  cursor: pointer;
  font-size: 14px;
}

.side nav a:hover { color: #1f2329; background: #f7f8fa; }

.side nav a.active { color: #165dff; background: #f0f5ff; }

.content {
  flex: 1;
}
</style>
"""

PLACEHOLDER_TMPL = """<template>
  <div class="ph">
    <h2>__TITLE__</h2>
    <p>__DESC__</p>
  </div>
</template>

<style scoped>
.ph {
  background: #fff;
  border: 1px dashed #d3d7de;
  border-radius: 8px;
  padding: 48px;
  text-align: center;
  color: #646a73;
}
.ph h2 { color: #1f2329; margin-bottom: 8px; }
</style>
"""


def write(path, content):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        f.write(content)


def layout(title, navs):
    return (LAYOUT_TMPL
            .replace("__NAVS__", navs)
            .replace("__TITLE__", title))


def placeholder(title, desc):
    return (PLACEHOLDER_TMPL
            .replace("__TITLE__", title)
            .replace("__DESC__", desc))


# 技师端
write(os.path.join(ROOT, "technician", "TechnicianLayout.vue"), layout("技师端", """[
  { path: '/technician', label: '接单工作台' },
  { path: '/technician/orders', label: '我的订单' },
  { path: '/technician/income', label: '收入结算' }
]"""))
write(os.path.join(ROOT, "technician", "TechnicianHome.vue"),
      placeholder("接单工作台", "在线状态 / 派单推送 / 接单拒单（骨架占位，待接口联调）"))

# 代理商端
write(os.path.join(ROOT, "agent", "AgentLayout.vue"), layout("代理商端", """[
  { path: '/agent', label: '城市工作台' },
  { path: '/agent/technicians', label: '技师招募' },
  { path: '/agent/orders', label: '城市订单' },
  { path: '/agent/income', label: '佣金提现' }
]"""))
write(os.path.join(ROOT, "agent", "AgentHome.vue"),
      placeholder("城市代理商工作台", "城市开通 / 技师招募 / 订单统计 / 佣金流水（骨架占位）"))

# 平台总后台
write(os.path.join(ROOT, "admin", "AdminLayout.vue"), layout("平台总后台", """[
  { path: '/admin', label: '运营看板' },
  { path: '/admin/technicians', label: '技师管理' },
  { path: '/admin/orders', label: '订单中心' },
  { path: '/admin/dispatch', label: '派单配置' },
  { path: '/admin/finance', label: '财务结算' },
  { path: '/admin/marketing', label: '营销配置' }
]"""))
write(os.path.join(ROOT, "admin", "AdminHome.vue"),
      placeholder("平台运营看板", "GMV / 订单量 / 城市热力 / 漏斗分析（骨架占位）"))

# 404
write(os.path.join(ROOT, "NotFoundView.vue"),
      placeholder("404", "页面不存在，请检查地址"))

print("四端布局与占位视图生成完成")
