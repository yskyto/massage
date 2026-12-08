<script setup lang="ts">
import { defineEmits } from 'vue'
import type { PropType } from 'vue'
import type { PermTreeNode } from '@/api/admin'
import { permTypeMap } from '@/constants/dicts'

defineOptions({ name: 'PermTreeNode' })

defineProps({
  node: { type: Object as PropType<PermTreeNode>, required: true },
  depth: { type: Number, required: true }
})
const emit = defineEmits<{
  (e: 'create', node: PermTreeNode | null): void
  (e: 'edit', node: PermTreeNode): void
  (e: 'toggle', node: PermTreeNode): void
  (e: 'remove', node: PermTreeNode): void
}>()
</script>

<template>
  <tr>
    <td :style="{ paddingLeft: `${16 + depth * 28}px` }">
      <span class="perm-name">{{ node.permName }}</span>
      <code class="perm-code">{{ node.permCode }}</code>
      <span v-if="node.path" class="perm-path">{{ node.path }}</span>
    </td>
    <td>
      <span class="badge" :class="{
        'badge-ok': node.permType === 1,
        'badge-gray': node.permType === 2,
        'badge-off': node.permType === 3
      }">{{ permTypeMap[node.permType] ?? node.permType }}</span>
    </td>
    <td>{{ node.sort }}</td>
    <td>
      <span class="badge" :class="node.status === 1 ? 'badge-ok' : 'badge-off'">
        {{ node.status === 1 ? '启用' : '停用' }}
      </span>
    </td>
    <td class="ops">
      <button class="btn" @click="emit('create', node)">新增子权限</button>
      <button class="btn" @click="emit('edit', node)">编辑</button>
      <button class="btn" @click="emit('toggle', node)">{{ node.status === 1 ? '停用' : '启用' }}</button>
      <button class="btn danger" @click="emit('remove', node)">删除</button>
    </td>
  </tr>
  <template v-for="child in (node.children || [])" :key="child.id">
    <PermTreeNode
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
.perm-name { font-weight: 600; margin-right: 8px; }
.perm-code { color: var(--text-3); font-size: 12px; margin-right: 8px; }
.perm-path { color: var(--primary); font-size: 12px; }
.ops { display: flex; gap: 8px; flex-wrap: wrap; }
</style>
