<script setup>
import { computed, ref } from 'vue'
import { NModal, NInput, NButton, useMessage } from 'naive-ui'
import { Link2, X, UserRound, Copy } from '@lucide/vue'
import { newId, validAccount } from '../../storage/identity.js'
const props = defineProps({ doc: Object, user: Object, remote: Boolean })
const emit = defineEmits(['close', 'change'])
const message = useMessage()
const account = ref('')
const role = ref('view')
const canManage = computed(() => props.doc.role === 'owner')
const url = computed(() => {
  if (!props.doc.link) return ''
  const link = new URL(location.pathname, location.origin)
  link.searchParams.set('doc', props.doc.id)
  link.hash = `share=${props.doc.link.token}`
  return link.href
})
function invite() {
  const id = account.value.trim().toLowerCase()
  if (!validAccount(id) || id === props.user.account) {
    return message.error('请输入其他成员的账号')
  }
  emit('change', 'member', { id, role: role.value })
  account.value = ''
}
function setLink(value) {
  emit('change', 'link', value ? { token: props.doc.link?.token || newId(), role: value } : null)
}
async function copy() {
  try {
    await navigator.clipboard.writeText(url.value)
    message.success('链接已复制')
  } catch {
    message.error('请手动复制链接')
  }
}
</script>
<template>
  <n-modal :show="true" class="panel" preset="card" title="分享与权限" @update:show="emit('close')">
    <div class="stack">
      <form v-if="canManage" class="row" @submit.prevent="invite">
        <n-input
          v-model:value="account"
          class="grow"
          placeholder="成员账号"
          :input-props="{ 'aria-label': '成员账号' }"
        />
        <select v-model="role" aria-label="邀请权限">
          <option value="view">只读</option>
          <option value="edit">可编辑</option>
        </select>
        <n-button attr-type="submit" type="primary" :disabled="!account.trim()">添加</n-button>
      </form>
      <div class="row">
        <UserRound /><span class="truncate grow">{{ canManage ? user.name : doc.owner }}</span
        ><span class="muted">所有者</span>
      </div>
      <div v-for="[id, permission] in doc.members" :key="id" class="row">
        <UserRound /><span class="truncate grow">{{ id }}</span>
        <select
          :aria-label="`${id} 的权限`"
          :disabled="!canManage"
          :value="permission"
          @change="emit('change', 'member', { id, role: $event.target.value })"
        >
          <option value="view">只读</option>
          <option value="edit">可编辑</option>
        </select>
        <button
          v-if="canManage"
          class="icon-btn"
          title="移除成员"
          aria-label="移除成员"
          @click="emit('change', 'member', { id })"
        >
          <X />
        </button>
      </div>
      <div v-if="remote && canManage" class="row">
        <span class="grow">房间内其他人</span>
        <select
          aria-label="房间权限"
          :value="doc.roomRole || ''"
          @change="emit('change', 'roomRole', $event.target.value)"
        >
          <option value="">无权限</option>
          <option value="view">只读</option>
          <option value="edit">可编辑</option>
        </select>
      </div>
      <div class="row links">
        <Link2 /><span class="grow">链接分享</span>
        <select
          aria-label="链接权限"
          :disabled="!canManage"
          :value="doc.link?.role || ''"
          @change="setLink($event.target.value)"
        >
          <option value="">关闭</option>
          <option value="view">只读</option>
          <option value="edit">可编辑</option>
        </select>
      </div>
      <div v-if="url && canManage" class="row">
        <n-input readonly class="grow" :value="url" @focus="$event.target.select()" />
        <button class="btn" @click="copy"><Copy />复制链接</button>
      </div>
      <small>{{ remote ? '限同一协作房间' : '限此浏览器' }} · 权限仅在前端生效</small>
    </div>
  </n-modal>
</template>
<style scoped>
select {
  padding: 6px 4px;
  border-radius: 6px;
  background: var(--soft);
  border: none;
}
.links {
  padding-top: 16px;
  border-top: 1px solid var(--line);
}
</style>
