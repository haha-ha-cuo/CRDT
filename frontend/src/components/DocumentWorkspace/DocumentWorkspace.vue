<script setup>
import { computed, defineAsyncComponent, h, onBeforeUnmount, ref, toRef, watch } from 'vue'
import { NDropdown, NModal, NPopover, NSpin, useDialog, useMessage } from 'naive-ui'
import {
  ArrowLeft,
  CloudCheck,
  CloudOff,
  RefreshCw,
  History,
  Share2,
  Star,
  Ellipsis,
  Download,
  Pencil,
  Trash2,
  Copy,
  Keyboard,
  FileSpreadsheet,
  Eye,
} from '@lucide/vue'
import { workbookRows } from '../../spreadsheet/cells.js'
import { importSheet, templateData } from '../../spreadsheet/templates.js'
import { useDocuments } from '../../storage/documents.js'
import DocumentSidebar from '../DocumentSidebar/DocumentSidebar.vue'
import DocumentLibrary from '../DocumentLibrary/DocumentLibrary.vue'

const AccountDialog = defineAsyncComponent(() => import('../AccountDialog/AccountDialog.vue'))
const VersionDialog = defineAsyncComponent(() => import('../VersionDialog/VersionDialog.vue'))
const ShareDialog = defineAsyncComponent(() => import('../ShareDialog/ShareDialog.vue'))
const CreateDocumentDialog = defineAsyncComponent(
  () => import('../CreateDocumentDialog/CreateDocumentDialog.vue'),
)
const SpreadsheetEditor = defineAsyncComponent(
  () => import('../SpreadsheetEditor/SpreadsheetEditor.vue'),
)
const message = useMessage()
const props = defineProps({
  user: Object,
  submit: Function,
  logout: Function,
  authenticated: Function,
})
const user = toRef(props, 'user')
const {
  documents,
  status,
  synced,
  cursor,
  online,
  activeId,
  active,
  opening,
  openError,
  fileLoading,
  fileError,
  reload,
  available,
  readContent,
  saveDraft,
  takeDraft,
  stars,
  star,
  choose,
  add,
  mutate,
} = useDocuments(user, props.authenticated)
const dialog = useDialog()
const collapsed = ref(false)
const page = ref('首页')
const modal = ref('')
const targetId = ref(null)
const template = ref(null)
const target = computed(() =>
  active.value?.id === targetId.value
    ? active.value
    : documents.value.find((d) => d.id === targetId.value),
)
const pinned = computed(() =>
  documents.value.filter((doc) => !doc.deleted && stars.value.includes(doc.id)),
)
const uploader = ref(null)
const editor = ref(null)
const busy = ref(false)
const connection = computed(
  () =>
    ({
      connecting: [RefreshCw, '连接中'],
      disconnected: [CloudOff, '协作服务已断开'],
      connected: [CloudCheck, '已连接协作服务'],
    })[status.value],
)
const options = computed(() =>
  [
    active.value?.role === 'owner' && ['rename', '重命名', Pencil],
    ['duplicate', '创建副本', Copy],
    ['export', '导出 .xlsx', Download],
    ['help', '快捷键', Keyboard],
    active.value?.role === 'owner' && ['delete', '移到回收站', Trash2],
  ]
    .filter(Boolean)
    .map(([key, label, icon]) => ({ key, label, icon: () => h(icon) })),
)

watch(activeId, () => {
  modal.value = ''
})
function pauseEditor() {
  const draft = editor.value?.pause()
  if (draft) saveDraft(activeId.value, draft)
  dialog.destroyAll()
  modal.value = ''
}
watch(
  synced,
  (connected) => {
    if (!connected) pauseEditor()
  },
  { flush: 'sync' },
)
watch(
  editor,
  (instance) => {
    if (!instance || active.value?.role === 'view') return
    const draft = takeDraft(activeId.value)
    if (draft) {
      instance.resume(draft)
      message.info('已恢复断线前的输入，按 Enter 确认或 Esc 取消')
    }
  },
  { flush: 'post' },
)
onBeforeUnmount(() => {
  pauseEditor()
  document.title = 'Gridly · 协作表格'
})
watch(
  () => active.value?.title,
  (name) => {
    document.title = name ? `${name} · Gridly` : 'Gridly · 协作表格'
  },
)

function open(id) {
  editor.value?.save()
  choose(id)
}
function switchPage(next) {
  page.value = next
  reload()
}
function create(value) {
  template.value = value
  modal.value = 'create'
}
async function perform(operation) {
  if (busy.value) return false
  busy.value = true
  try {
    await operation()
    return true
  } catch (e) {
    if (e.status !== 401 || e.collaboration) message.error(e.message)
    return false
  } finally {
    busy.value = false
  }
}
function saveTitle(title) {
  return perform(async () => {
    if (modal.value === 'rename') await mutate(target.value, 'title', title)
    else open(await add(title, template.value ? templateData(template.value) : {}))
    modal.value = ''
  })
}
async function upload(event) {
  const file = event.target.files[0]
  if (!file) return
  event.target.value = ''
  const account = user.value.id
  await perform(async () => {
    const data = await importSheet(file).catch((e) => {
      throw new Error(e.message.startsWith('仅支持') ? e.message : '导入失败，请检查表格')
    })
    if (account !== user.value.id) return
    open(await add(file.name.replace(/\.[^.]+$/, '').slice(0, 120) || '导入表格', data))
  })
}
async function download(doc) {
  try {
    const rows = workbookRows(doc.cells, doc.formats)
    const { default: writeExcelFile } = await import('write-excel-file/browser')
    await writeExcelFile(rows).toFile(`${doc.title.replace(/[<>:"/\\|?*]/g, '_')}.xlsx`)
  } catch {
    message.error('导出失败，请重试')
  }
}
function action(key, doc = active.value) {
  editor.value?.save()
  if (key === 'star') return star(doc.id)
  if (key === 'export') return perform(async () => download(await readContent(doc)))
  if (key === 'duplicate')
    return perform(async () =>
      open(await add(`${doc.title.slice(0, 115)} 副本`, await readContent(doc))),
    )
  if (key === 'versions' && !doc.entry) {
    return perform(async () => {
      await choose(doc.id)
      if (active.value?.id === doc.id && synced.value) action('versions', active.value)
    })
  }
  if (key === 'restore') return perform(() => mutate(doc, 'deleted', null))
  if (key === 'delete' || key === 'purge') {
    const text = key === 'delete' ? '移到回收站' : '永久删除'
    dialog.create({
      title: text,
      content: `${text}「${doc.title}」？`,
      positiveText: text,
      negativeText: '取消',
      onPositiveClick() {
        return perform(async () => {
          await mutate(doc, key === 'delete' ? 'deleted' : 'purge', Date.now())
          if (activeId.value === doc.id) open(null)
        })
      },
    })
    return
  }
  targetId.value = doc.id
  modal.value = key
}
</script>

<template>
  <div class="workspace">
    <div v-if="opening" class="center">
      <n-spin aria-label="加载中" />
      <p>正在验证权限并同步表格…</p>
      <a v-if="user.guest" class="btn" href="/">前往登录</a>
      <button v-else class="btn" @click="open(null)">返回工作台</button>
    </div>
    <template v-else-if="!activeId">
      <DocumentSidebar
        v-model:collapsed="collapsed"
        :user="user"
        :page="page"
        :pinned="pinned"
        @page="switchPage"
        @open="open"
        @help="modal = 'help'"
        @account="modal = 'account'"
      />
      <main>
        <DocumentLibrary
          :key="page + user.id"
          :page="page"
          :collapsed="collapsed"
          :synced="available"
          :loading="fileLoading"
          :error="fileError"
          :documents="documents"
          :stars="stars"
          @create="create"
          @open="open"
          @action="action"
          @expand="collapsed = false"
          @reload="reload"
          @import="uploader.click()"
        >
          <n-spin v-if="busy || fileLoading" :size="18" />
          <button
            v-else
            class="icon-btn"
            title="刷新文档列表"
            aria-label="刷新文档列表"
            @click="reload"
          >
            <RefreshCw />
          </button>
          <span class="connection" :title="connection[1]" :aria-label="connection[1]"
            ><component :is="connection[0]"
          /></span>
        </DocumentLibrary>
        <input ref="uploader" type="file" hidden accept=".xlsx,.xls,.csv" @change="upload" />
      </main>
    </template>
    <div v-else-if="openError" class="center">
      <p role="alert">{{ openError }}</p>
      <div class="row">
        <button class="btn" @click="choose(activeId, true)">重试</button>
        <a v-if="user.guest" class="btn" href="/">前往登录</a>
        <button v-else class="btn" @click="open(null)">返回工作台</button>
      </div>
    </div>
    <main v-else-if="active?.entry">
      <header class="editor-head row">
        <span v-if="user.guest" class="row readonly">{{ user.name }}</span>
        <button
          v-else
          class="icon-btn"
          title="返回工作台"
          aria-label="返回工作台"
          @click="open(null)"
        >
          <ArrowLeft />
        </button>
        <FileSpreadsheet class="file" />
        <button
          class="name truncate"
          :title="active.title"
          @click="active.role === 'owner' && action('rename')"
        >
          {{ active.title }}
        </button>
        <button
          v-if="!user.guest"
          class="icon-btn"
          aria-label="星标"
          title="星标"
          @click="star(active.id)"
        >
          <Star :class="{ starred: stars.includes(active.id) }" />
        </button>
        <span class="connection" :title="connection[1]" :aria-label="connection[1]"
          ><component :is="connection[0]"
        /></span>
        <span class="grow"></span>
        <span v-if="active.role === 'view'" class="row readonly"><Eye />只读</span>
        <span v-if="online.length" class="row peers">
          <span v-for="peer in online.slice(0, 3)" :key="peer.id" class="row peer">
            <span class="truncate" :title="peer.name">{{ peer.name }}</span>
            <span class="address">{{ peer.cell }}</span>
          </span>
          <n-popover v-if="online.length > 3" trigger="click" placement="bottom-end">
            <template #trigger>
              <button class="peer" aria-label="查看全部协作者">+{{ online.length - 3 }}</button>
            </template>
            <div class="peer-list">
              <div v-for="peer in online" :key="peer.id" class="row">
                <span class="grow">{{ peer.name }}</span>
                <span class="address">{{ peer.cell }}</span>
              </div>
            </div>
          </n-popover>
        </span>
        <template v-if="!user.guest">
          <button
            class="icon-btn"
            title="版本历史"
            aria-label="版本历史"
            @click="action('versions')"
          >
            <History />
          </button>
          <button class="btn dark" @click="action('share')">
            <Share2 />{{ active.role === 'owner' ? '分享' : '文档地址' }}
          </button>
          <n-dropdown
            :options="options"
            trigger="click"
            placement="bottom-end"
            @select="action($event)"
          >
            <button class="icon-btn" title="更多操作" aria-label="更多操作"><Ellipsis /></button>
          </n-dropdown>
        </template>
      </header>
      <SpreadsheetEditor
        v-if="active.formats"
        :key="active.id"
        ref="editor"
        :entry="active.entry"
        :readonly="active.role === 'view'"
        :peers="online"
        @cursor="cursor = $event"
      />
    </main>
    <div v-else class="center">
      <p>文档不存在或无权访问</p>
      <a v-if="user.guest" class="btn" href="/">前往登录</a>
      <button v-else class="btn" @click="open(null)">返回工作台</button>
    </div>
  </div>
  <AccountDialog
    v-if="modal === 'account'"
    :user="user"
    :submit="submit"
    :logout="logout"
    @close="modal = ''"
  />
  <CreateDocumentDialog
    v-if="modal === 'create' || (modal === 'rename' && target)"
    :doc="modal === 'rename' ? target : null"
    :template="template"
    :busy="busy"
    @submit="saveTitle"
    @close="modal = ''"
  />
  <ShareDialog
    v-if="modal === 'share' && target"
    :key="target.id"
    :doc="target"
    :user="user"
    :request="authenticated"
    @close="modal = ''"
  />
  <VersionDialog
    v-if="modal === 'versions' && target?.versions"
    :doc="target"
    :user="user"
    @close="modal = ''"
  />
  <n-modal
    :show="modal === 'help'"
    preset="card"
    class="panel"
    title="快捷键"
    @update:show="modal = ''"
  >
    <div class="stack">
      <div
        v-for="(keys, label) in {
          搜索文档: '⌘ / Ctrl + K',
          编辑单元格: 'Enter / F2',
          查找: '⌘ / Ctrl + F',
          '复制、粘贴': '⌘ / Ctrl + C、V',
          '撤销、重做': '⌘ / Ctrl + Z、Y',
          取消编辑: 'Esc',
        }"
        :key="label"
        class="row"
      >
        <span class="grow">{{ label }}</span
        ><kbd>{{ keys }}</kbd>
      </div>
      <small
        >点击行号可设置整行格式。多人同时修改同一格时，Yjs
        按客户端标识确定保留值；已同步后再修改则覆盖旧值。</small
      >
    </div>
  </n-modal>
</template>

<style scoped>
.workspace {
  display: flex;
  min-width: 1200px;
  height: 100vh;
  --gutter: 48px;
}
main,
.center {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}
.center {
  align-items: center;
  justify-content: center;
  gap: 12px;
}
.connection {
  display: grid;
  place-items: center;
  color: #7a7e87;
  padding: 0 18px 0 0;
  border-right: 1px solid var(--line);
  margin-right: 6px;
}
.connection .lucide {
  width: 19px;
  height: 19px;
}
.editor-head {
  padding: 0 18px;
  min-height: 62px;
  border-bottom: 1px solid var(--line);
}
.editor-head .connection {
  border: 0;
  padding: 0;
}
.editor-head .btn {
  height: 34px;
  padding: 0 14px;
}
.name {
  font-weight: 600;
  font-size: 16px;
}
.file {
  color: var(--blue);
  width: 21px;
  height: 21px;
}
.readonly {
  font-size: 12px;
  color: var(--muted);
  white-space: nowrap;
}
.peers {
  gap: 6px;
}
.peer {
  padding: 4px 10px;
  border-radius: 14px;
  background: #fff4de;
  color: #784608;
  font-size: 13px;
}
.peer .truncate {
  max-width: 96px;
}
.address {
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  font-weight: 600;
}
.peer-list {
  width: 240px;
  max-height: 320px;
  overflow: auto;
  overflow-wrap: anywhere;
}
.peer-list .row {
  padding: 5px 0;
}
</style>
