<script setup lang="ts">
import { defineEmits } from 'vue'
import type { PropType } from 'vue'
import type { OrgNode } from '@/api/admin'
import { orgTypeMap } from '@/constants/dicts'

defineOptions({ name: 'OrgTreeNode' })

defineProps({
  node: { type: Object as PropType<OrgNode>, required: true },
  depth: { type: Number, required: true }
})
const emit = defineEmits<{
  (e: 'create', node: OrgNode | null): void
  (e: 'edit', node: OrgNode): void
  (e: 'toggle', node: OrgNode): void
  (e: 'remove', node: OrgNode): void
}>()
</script>

<template>
  <tr :style="{ backgroundColor: depth % 2 === 0 ? undefined : 'var(--bg-2, #f8fafc)' }">
    <td :style="{ paddingLeft: `${16 + depth * 24}px` }">
      <span class="org-name">{{ node.orgName }}</span>
      <code class="org-code">{{ node.orgCode }}</code>
    </td>
    <td>{{ orgTypeMap[node.orgType] ?? node.orgType }}</td>
    <td>{{ node.cityCode || '—' }}</td>
    <td>{{ (node.leader || '—') + (node.leaderPhone ? `（${node.leaderPhone}）` : '') }}</td>
    <td>{{ node.sort }}</td>
    <td>
      <span class="badge" :class="node.status === 1 ? 'badge-ok' : 'badge-off'">
        {{ node.status === 1 ? '启用' : '停用' }}
      </span>
    </td>
    <td class="ops">
      <button class="btn" @click="emit('create', node)">新增子组织</button>
      <button class="btn" @click="emit('edit', node)">编辑</button>
      <button class="btn" @click="emit('toggle', node)">{{ node.status === 1 ? '停用' : '启用' }}</button>
      <button class="btn danger" @click="emit('remove', node)">删除</button>
    </td>
  </tr>
  <template v-for="child in (node.children || [])" :key="child.id">
    <OrgTreeNode
      :node="child"
      :depth="depth + 1"
      @create="(n) => emit('create', n)"
      @edit="(n) => emit('edit', n)"
      @toggle="(n) => emit('toggle', n)"
      @remove="(n) => emit('remove', n)"
    />
  </template>
</template>

<style scoped>
.org-name { font-weight: 600; margin-right: 8px; }
.org-code { color: var(--text-3); font-size: 12px; }
.ops { display: flex; gap: 8px; flex-wrap: wrap; }
</style>
