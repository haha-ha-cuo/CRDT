<script setup>
import { computed, onMounted, ref } from 'vue'
import { NModal, NInput, NSelect, useDialog, useMessage } from 'naive-ui'
import { Copy, Link2, Users, UserMinus, RefreshCw } from '@lucide/vue'
import { validAccount } from '../../storage/identity.js'
import { documentUrl, sharingApi } from '../../storage/sharing.js'

const props = defineProps({ doc: Object, user: Object, request: Function })
const emit = defineEmits(['close'])
const message = useMessage()
const dialog = useDialog()
const owner = computed(() => props.doc.role === 'owner')
const api = sharingApi(props.doc.id, props.request)
const roles = [
  { label: '仅查看', value: 'view' },
  { label: '可编辑', value: 'edit' },
]
const scopes = [
  { label: '仅受邀成员', value: 'members' },
  { label: '获得链接的登录用户', value: 'signedIn' },
  { label: '任何获得链接的人（免登录）', value: 'anyone' },
]
const durations = [
  { label: '1 天', value: 1 },
  { label: '7 天', value: 7 },
  { label: '30 天', value: 30 },
  { label: '永久', value: 0 },
]
const tab = ref(props.doc.role === 'owner' ? 'links' : 'members')
const members = ref([])
const link = ref(null)
const scope = ref('members')
const account = ref('')
const memberRole = ref('view')
const linkRole = ref('view')
const days = ref(7)
const busy = ref(false)
const error = ref('')
const addressInput = ref(null)
const address = computed(() => documentUrl(props.doc.id, link.value?.token))
const legacy = computed(() => link.value?.scope === 'legacy')
const dirty = computed(
  () =>
    link.value &&
    (scope.value !== link.value.scope ||
      (scope.value !== 'members' &&
        (linkRole.value !== link.value.role || days.value !== (link.value.expiresAt ? -1 : 0)))),
)
const expiryOptions = computed(() =>
  link.value?.expiresAt
    ? [{ label: date.format(new Date(link.value.expiresAt)) + ' 到期', value: -1 }, ...durations]
    : durations,
)
const date = new Intl.DateTimeFormat('zh-CN', { dateStyle: 'short', timeStyle: 'short' })

async function run(action) {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    await action?.()
  } catch (e) {
    error.value = e.message
  }
  try {
    if (tab.value === 'members') members.value = await api.members()
    else {
      link.value = await api.current()
      scope.value = legacy.value ? 'signedIn' : link.value.scope
      linkRole.value = link.value.role || 'view'
      days.value = link.value.token ? (link.value.expiresAt ? -1 : 0) : 7
    }
  } catch (e) {
    members.value = []
    link.value = null
    error.value = e.message
  } finally {
    busy.value = false
  }
}

onMounted(() => {
  if (owner.value) run()
})

function switchTab(next) {
  tab.value = next
  run()
}

function invite() {
  const id = account.value.trim().toLowerCase()
  if (!validAccount(id)) {
    error.value = '请输入有效的注册账号'
    return
  }
  run(async () => {
    await api.invite(id, memberRole.value)
    account.value = ''
    message.success('已添加成员，对方可在「与我共享」中打开文档')
  })
}

function change(member, role) {
  run(async () => {
    await api.change(member.userId, role)
    message.success('成员权限已更新')
  })
}

function saveLink(reset = false, close = false) {
  const next = close ? 'members' : scope.value
  const save = () =>
    run(async () => {
      const expiresAt =
        days.value === -1
          ? link.value.expiresAt
          : days.value
            ? new Date(Date.now() + days.value * 86400000).toISOString()
            : null
      await api.configure({
        linkId: link.value.linkId,
        scope: next,
        role: linkRole.value,
        expiresAt,
        reset,
      })
      message.success(
        next === 'members' ? '已关闭链接分享' : reset ? '链接已重置，请重新发送' : '分享设置已保存',
      )
    })
  if (!reset && !legacy.value && next !== 'members') return save()
  dialog.create({
    title: next === 'members' ? '关闭分享' : reset ? '重置链接' : '替换旧链接',
    content: '此前发出的分享链接和访问凭证将失效，单独邀请的成员不受影响。',
    positiveText: '确认',
    negativeText: '取消',
    onPositiveClick: save,
  })
}

function confirmRemoval(member) {
  dialog.create({
    title: '移除成员',
    content: `移除「${member.nickname}」（${member.account}）的成员权限？对方仍可通过有效分享链接访问。`,
    positiveText: '移除',
    negativeText: '取消',
    onPositiveClick: () =>
      run(async () => {
        await api.remove(member.userId)
        message.success('已移除成员')
      }),
  })
}

async function copy() {
  const input = addressInput.value
  try {
    await navigator.clipboard.writeText(address.value)
  } catch {
    if (input !== addressInput.value) return
    input.focus()
    input.select()
    try {
      if (document.execCommand('copy')) return message.success('已复制')
    } catch {
      // Keep the address selected for manual copying.
    }
    return message.info('地址已选中，请按 Ctrl+C 或 ⌘C 复制')
  }
  message.success('已复制')
}
</script>

<template>
  <n-modal
    :show="true"
    preset="card"
    class="panel"
    style="width: min(520px, calc(100vw - 32px))"
    :closable="!busy"
    :mask-closable="!busy"
    :close-on-esc="!busy"
    @update:show="emit('close')"
  >
    <template #header
      ><div class="heading truncate" :title="doc.title">
        {{ owner ? '分享' : '文档地址' }} · {{ doc.title }}
      </div></template
    >
    <div class="stack">
      <template v-if="owner">
        <div class="row tabs">
          <button
            class="row"
            :aria-pressed="tab === 'links'"
            :disabled="busy"
            @click="switchTab('links')"
          >
            <Link2 />分享链接
          </button>
          <button
            class="row"
            :aria-pressed="tab === 'members'"
            :disabled="busy"
            @click="switchTab('members')"
          >
            <Users />成员管理
          </button>
          <span class="grow"></span>
          <button class="icon-btn" aria-label="刷新" title="刷新" :disabled="busy" @click="run()">
            <RefreshCw />
          </button>
        </div>
        <template v-if="tab === 'members'">
          <form class="row" @submit.prevent="invite">
            <n-input
              class="grow"
              v-model:value="account"
              placeholder="输入对方的注册账号"
              :input-props="{ 'aria-label': '成员账号' }"
              :maxlength="64"
              :disabled="busy"
            />
            <n-select
              class="role"
              aria-label="邀请权限"
              v-model:value="memberRole"
              :options="roles"
              :disabled="busy"
            />
            <button class="btn dark" :disabled="busy || !account.trim()">邀请</button>
          </form>
          <div class="list">
            <div class="row item">
              <span class="avatar">{{ user.name.slice(0, 1) }}</span>
              <div class="grow">
                <strong class="truncate">{{ user.name }}（我）</strong
                ><small class="truncate">{{ user.account }}</small>
              </div>
              <span class="muted">所有者</span>
            </div>
            <div v-for="member in members" :key="member.userId" class="row item">
              <span class="avatar">{{ member.nickname.slice(0, 1) }}</span>
              <div class="grow">
                <strong class="truncate" :title="member.nickname">{{ member.nickname }}</strong
                ><small class="truncate" :title="member.account">{{ member.account }}</small>
              </div>
              <n-select
                class="role"
                size="small"
                :aria-label="member.account + ' 的权限'"
                :options="roles"
                :value="member.role"
                :disabled="busy"
                @update:value="change(member, $event)"
              />
              <button
                class="icon-btn"
                :aria-label="'移除 ' + member.account"
                title="移除成员"
                :disabled="busy"
                @click="confirmRemoval(member)"
              >
                <UserMinus />
              </button>
            </div>
          </div>
        </template>
        <template v-else-if="link">
          <small v-if="legacy">旧链接仍需登录。保存设置会用一个固定链接替换所有旧链接。</small>
          <label
            >访问范围<n-select
              aria-label="访问范围"
              v-model:value="scope"
              :options="scopes"
              :disabled="busy"
          /></label>
          <div v-if="scope !== 'members'" class="row">
            <label class="grow"
              >访问权限<n-select
                aria-label="访问权限"
                v-model:value="linkRole"
                :options="roles"
                :disabled="busy"
            /></label>
            <label class="grow"
              >有效期<n-select
                aria-label="有效期"
                v-model:value="days"
                :options="expiryOptions"
                :disabled="busy"
            /></label>
          </div>
          <small v-if="scope === 'members'"
            >只有所有者和受邀成员能打开文档，成员权限可在「成员管理」中设置。</small
          >
          <small v-else-if="scope === 'anyone'"
            >任何拿到链接的人都可免登录{{
              linkRole === 'edit' ? '编辑' : '查看'
            }}，包括收到转发的人。登录成员按成员权限访问。</small
          >
          <small v-else>拿到链接的人登录后即可访问。受邀成员按成员权限访问。</small>
          <div v-if="link.linkId || dirty" class="row controls">
            <button
              v-if="link.linkId && scope !== 'members'"
              class="danger"
              :disabled="busy"
              @click="saveLink(false, true)"
            >
              关闭分享
            </button>
            <span class="grow"></span>
            <button
              v-if="link.token && !dirty"
              class="row"
              :disabled="busy"
              @click="saveLink(true)"
            >
              <RefreshCw />重置链接
            </button>
            <button v-if="dirty" class="btn dark" :disabled="busy" @click="saveLink()">
              {{ scope === 'members' ? '关闭分享' : '保存设置' }}
            </button>
          </div>
        </template>
        <p v-if="error" role="alert" class="danger">{{ error }}</p>
      </template>
      <div v-if="!owner || (tab === 'links' && link && !dirty)" class="address">
        <div class="row">
          <n-input
            ref="addressInput"
            readonly
            class="grow"
            :value="address"
            :input-props="{ 'aria-label': link?.token ? '分享链接' : '文档地址' }"
            @click="$event.target.select?.()"
            @focus="$event.target.select()"
          />
          <button class="btn dark" :disabled="busy" @click="copy">
            <Copy />{{ link?.token ? '复制链接' : '复制地址' }}
          </button>
        </div>
        <small>{{
          link?.token ? '更改权限无需重新发送链接。' : '复制文档地址不会授予访问权限。'
        }}</small>
      </div>
    </div>
  </n-modal>
</template>

<style scoped>
.heading {
  max-width: min(420px, calc(100vw - 132px));
}
.stack {
  grid-template-columns: minmax(0, 1fr);
}
.tabs {
  border-bottom: 1px solid var(--line);
  gap: 22px;
}
.tabs button[aria-pressed] {
  padding: 0 0 12px;
  color: var(--muted);
  border-bottom: 2px solid transparent;
}
.tabs button[aria-pressed='true'] {
  color: var(--ink);
  font-weight: 600;
  border-color: currentColor;
}
.tabs .icon-btn {
  margin-bottom: 10px;
}
.list {
  max-height: 32vh;
  overflow: auto;
}
.item {
  min-height: 60px;
  gap: 12px;
  padding: 8px 2px;
}
.item + .item {
  border-top: 1px solid var(--line);
}
.avatar {
  flex: none;
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 50%;
  background: #eef1ff;
  color: #3855c9;
  font-weight: 600;
}
strong,
small {
  display: block;
}
strong {
  font-weight: 550;
}
.role {
  width: 104px;
}
form {
  align-items: flex-end;
}
label {
  font-size: 13px;
  line-height: 2.1;
}
.controls button {
  font-size: 13px;
}
.address {
  border-top: 1px solid var(--line);
  padding-top: 16px;
}
.address small {
  margin-top: 8px;
}
</style>
