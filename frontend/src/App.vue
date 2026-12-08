<script setup lang="ts">
import { onMounted } from 'vue'
import { useAppStore } from '@/stores/app'

const app = useAppStore()

onMounted(() => {
  app.restore()
})
</script>

<template>
  <!-- C 端 H5：无全局壳，各页面自管布局（首页/列表/详情/工作台/登录均为移动优先全屏体验） -->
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
  --primary: #0fa36b;
  --primary-weak: #e8f7f0;
  --danger: #d54941;
  --danger-weak: #fdeceb;
  --warning: #e6a23c;
  --ok: #0fa36b;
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
</style>
