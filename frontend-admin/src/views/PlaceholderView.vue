<script setup lang="ts">
import { useRoute } from 'vue-router'

const route = useRoute()
const moduleName = route.meta.module as string
</script>

<template>
  <section class="card">
    <h2>{{ moduleName }}</h2>
    <p class="muted">
      模块建设中：对应后端数据接口将在后续阶段接入（技师域 B / 交易域 C / 支付结算 D / 运营 E）。
      当前该菜单已按角色权限点渲染，接口接入后本页自动升级为真实数据表格。
    </p>
  </section>
</template>
