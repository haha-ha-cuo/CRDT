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
const durations = [
  { label: '1 天', value: 1 },
  { label: '7 天', value: 7 },
  { label: '30 天', value: 30 },
  { label: '长期有效', value: 0 },
]
const tab = ref('members')
const members = ref([])
const links = ref([])
const account = ref('')
const memberRole = ref('view')
const linkRole = ref('view')
const days = ref(7)
const busy = ref(false)
const error = ref('')
const created = ref(null)
const addressInput = ref(null)
const address = computed(() =>
  documentUrl(props.doc.id, tab.value === 'links' ? created.value?.token : null),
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
      links.value = await api.links()
      if (!links.value.some((link) => link.linkId === created.value?.linkId)) created.value = null
    }
  } catch (e) {
    members.value = []
    links.value = []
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

function create() {
  run(async () => {
    created.value = await api.createLink(linkRole.value, days.value)
  })
}

function changeLink(link, role) {
  run(async () => {
    await api.changeLink(link.linkId, role)
    message.success('链接权限已更新，无需重新发送链接')
  })
}

function confirmRemoval(item) {
  const member = !!item.userId
  const title = member ? '移除成员' : '撤销链接'
  dialog.create({
    title,
    content: member
      ? `移除「${item.nickname}」（${item.account}）的成员权限？对方仍可通过有效分享链接访问。`
      : `撤销链接 ${item.linkId.slice(0, 8)}？通过该链接获得的访问权限也会失效。`,
    positiveText: member ? '移除' : '撤销',
    negativeText: '取消',
    onPositiveClick: () =>
      run(async () => {
        if (member) await api.remove(item.userId)
        else {
          await api.revoke(item.linkId)
          if (item.linkId === created.value?.linkId) created.value = null
        }
        message.success(member ? '已移除成员' : '已撤销链接')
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
            :aria-pressed="tab === 'members'"
            :disabled="busy"
            @click="switchTab('members')"
          >
            <Users />成员管理
          </button>
          <button
            class="row"
            :aria-pressed="tab === 'links'"
            :disabled="busy"
            @click="switchTab('links')"
          >
            <Link2 />分享链接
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
        <template v-else>
          <form class="row" @submit.prevent="create">
            <label class="grow"
              >访问权限<n-select v-model:value="linkRole" :options="roles" :disabled="busy"
            /></label>
            <label class="grow"
              >有效期<n-select v-model:value="days" :options="durations" :disabled="busy"
            /></label>
            <button class="btn dark" :disabled="busy">创建链接</button>
          </form>
          <small>修改权限会影响所有通过该链接访问的人。已添加的成员以成员权限为准。</small>
          <div class="list">
            <div v-for="link in links" :key="link.linkId" class="row item">
              <span class="avatar"><Link2 /></span>
              <div class="grow">
                <strong
                  >链接 {{ link.linkId.slice(0, 8)
                  }}{{ created?.linkId === link.linkId ? '（新建）' : '' }}</strong
                >
                <small
                  >{{ date.format(new Date(link.createdAt)) }} 创建 ·
                  {{
                    link.expiresAt ? date.format(new Date(link.expiresAt)) + ' 到期' : '长期有效'
                  }}</small
                >
              </div>
              <n-select
                class="role"
                size="small"
                :aria-label="'链接 ' + link.linkId.slice(0, 8) + ' 的权限'"
                :value="link.role"
                :options="roles"
                :disabled="busy"
                @update:value="changeLink(link, $event)"
              />
              <button class="danger" :disabled="busy" @click="confirmRemoval(link)">撤销</button>
            </div>
            <p v-if="!busy && !links.length" class="muted">暂无有效链接</p>
          </div>
        </template>
        <p v-if="error" role="alert" class="danger">{{ error }}</p>
      </template>
      <div v-if="tab === 'members' || created" class="address">
        <div class="row">
          <n-input
            ref="addressInput"
            readonly
            class="grow"
            :value="address"
            :input-props="{ 'aria-label': tab === 'members' ? '文档地址' : '分享链接' }"
            @click="$event.target.select?.()"
            @focus="$event.target.select()"
          />
          <button class="btn" @click="copy">
            <Copy />{{ tab === 'members' ? '复制地址' : '复制链接' }}
          </button>
        </div>
        <small>{{
          tab === 'members'
            ? '普通文档地址仅供已有权限的账号使用。'
            : '请现在复制分享链接，关闭弹窗或再次创建后无法找回原链接。'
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
.address {
  border-top: 1px solid var(--line);
  padding-top: 16px;
}
.address small {
  margin-top: 8px;
}
</style>
