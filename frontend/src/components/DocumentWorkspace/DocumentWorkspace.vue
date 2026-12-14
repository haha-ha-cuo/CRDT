<script setup>
import { computed, defineAsyncComponent, h, ref, watch } from 'vue'
import { NDropdown, NModal, NSpin, useDialog, useMessage } from 'naive-ui'
import {
  ArrowLeft,
  CloudCheck,
  CloudOff,
  HardDrive,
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
import { useAccount } from '../../storage/accounts.js'
import { useDocuments } from '../../storage/documents.js'
import DocumentSidebar from '../DocumentSidebar/DocumentSidebar.vue'
import DocumentLibrary from '../DocumentLibrary/DocumentLibrary.vue'
import VersionDialog from '../VersionDialog/VersionDialog.vue'
import ShareDialog from '../ShareDialog/ShareDialog.vue'
import CreateDocumentDialog from '../CreateDocumentDialog/CreateDocumentDialog.vue'

const AccountDialog = defineAsyncComponent(() => import('../AccountDialog/AccountDialog.vue'))
const SpreadsheetEditor = defineAsyncComponent(
  () => import('../SpreadsheetEditor/SpreadsheetEditor.vue'),
)
const message = useMessage()
const { user, restoreSession, submit, logout } = useAccount(message.warning)
await restoreSession()
const {
  documents,
  status,
  cursor,
  online,
  activeId,
  active,
  stars,
  loading,
  failed,
  star,
  choose,
  add,
  snapshot,
  restore,
  mutate,
} = useDocuments(user)
const dialog = useDialog()
const collapsed = ref(false)
const page = ref('首页')
const modal = ref('')
const targetId = ref(null)
const template = ref(null)
const target = computed(() => documents.value.find((d) => d.id === targetId.value))
const pinned = computed(() =>
  documents.value.filter((doc) => !doc.deleted && stars.value.includes(doc.id)),
)
const uploader = ref(null)
const editor = ref(null)
const revision = ref(0)
const busy = ref(false)
const connection = computed(
  () =>
    ({
      local: [HardDrive, '本地工作区'],
      connecting: [RefreshCw, '连接中'],
      disconnected: [CloudOff, '离线编辑'],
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
watch(user, () => {
  page.value = '首页'
  modal.value = ''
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
function create(value) {
  template.value = value
  modal.value = 'create'
}
function saveTitle(title) {
  if (modal.value === 'rename') mutate(target.value, 'title', title)
  else open(add(title, template.value ? templateData(template.value) : {}))
  modal.value = ''
}
async function upload(event) {
  const file = event.target.files[0]
  if (!file) return
  event.target.value = ''
  busy.value = true
  try {
    const data = await importSheet(file)
    open(add(file.name.replace(/\.[^.]+$/, '').slice(0, 120) || '导入表格', data))
  } catch (e) {
    message.error(e.message.startsWith('仅支持') ? e.message : '导入失败，请检查表格')
  } finally {
    busy.value = false
  }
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
  if (key === 'export') return download(doc)
  if (key === 'duplicate') return open(add(`${doc.title.slice(0, 115)} 副本`, doc))
  if (key === 'restore') return mutate(doc, 'deleted', null)
  if (key === 'delete' || key === 'purge') {
    const text = key === 'delete' ? '移到回收站' : '永久删除'
    dialog.create({
      title: text,
      content: `${text}「${doc.title}」？`,
      positiveText: text,
      negativeText: '取消',
      onPositiveClick() {
        if (activeId.value === doc.id) open(null)
        mutate(doc, key === 'delete' ? 'deleted' : 'purge', Date.now())
      },
    })
    return
  }
  targetId.value = doc.id
  modal.value = key
}
function restoreVersion(version) {
  if (target.value?.role !== 'owner') return
  restore(target.value, version)
  revision.value++
  modal.value = ''
  message.success('已恢复版本')
}
function saveVersion(name) {
  if (target.value?.role === 'view') return
  snapshot(target.value, name)
  message.success('版本已保存')
}
</script>

<template>
  <div class="workspace">
    <div v-if="loading || failed" class="center">
      <span v-if="failed" role="alert">无法打开本地工作区</span>
      <n-spin v-else aria-label="加载中" />
    </div>
    <template v-else-if="!activeId">
      <DocumentSidebar
        v-model:collapsed="collapsed"
        :user="user"
        :page="page"
        :pinned="pinned"
        @page="page = $event"
        @open="open"
        @help="modal = 'help'"
        @account="modal = 'account'"
      />
      <main>
        <DocumentLibrary
          :key="page + user.id"
          :page="page"
          :collapsed="collapsed"
          :documents="documents"
          :stars="stars"
          @create="create"
          @open="open"
          @action="action"
          @expand="collapsed = false"
          @import="uploader.click()"
        >
          <n-spin v-if="busy" :size="18" />
          <span v-else class="connection" :title="connection[1]" :aria-label="connection[1]"
            ><component :is="connection[0]"
          /></span>
        </DocumentLibrary>
        <input ref="uploader" type="file" hidden accept=".xlsx,.xls,.csv" @change="upload" />
      </main>
    </template>
    <main v-else-if="active">
      <header class="editor-head row">
        <button class="icon-btn" title="返回工作台" aria-label="返回工作台" @click="open(null)">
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
        <button class="icon-btn" aria-label="星标" title="星标" @click="star(active.id)">
          <Star :class="{ starred: stars.includes(active.id) }" />
        </button>
        <span class="connection" :title="connection[1]" :aria-label="connection[1]"
          ><component :is="connection[0]"
        /></span>
        <span class="grow"></span>
        <span v-if="active.role === 'view'" class="row readonly"><Eye />只读</span>
        <span v-if="online.length" class="row faces">
          <span
            v-for="peer in online.slice(0, 4)"
            :key="peer.id"
            class="face"
            :title="`${peer.name} · ${peer.cell}`"
            >{{ peer.name.slice(0, 1) }}</span
          >
        </span>
        <button class="icon-btn" title="版本历史" aria-label="版本历史" @click="action('versions')">
          <History />
        </button>
        <button class="btn dark" @click="action('share')"><Share2 />分享</button>
        <n-dropdown
          :options="options"
          trigger="click"
          placement="bottom-end"
          @select="action($event)"
        >
          <button class="icon-btn" title="更多操作" aria-label="更多操作"><Ellipsis /></button>
        </n-dropdown>
      </header>
      <SpreadsheetEditor
        v-if="active.formats"
        :key="active.id + revision"
        ref="editor"
        :entry="active.entry"
        :readonly="active.role === 'view'"
        :peers="online"
        @cursor="cursor = $event"
      />
    </main>
    <div v-else class="center">
      <p>{{ status === 'connecting' ? '连接中' : '文档不存在或无权访问' }}</p>
      <button class="btn" @click="open(null)">返回工作台</button>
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
    @submit="saveTitle"
    @close="modal = ''"
  />
  <ShareDialog
    v-if="modal === 'share' && target"
    :doc="target"
    :user="user"
    :remote="status !== 'local'"
    @change="(key, value) => mutate(target, key, value)"
    @close="modal = ''"
  />
  <VersionDialog
    v-if="modal === 'versions' && target"
    :doc="target"
    @save="saveVersion"
    @restore="restoreVersion"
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
        <span class="grow">{{ label }}</span><kbd>{{ keys }}</kbd>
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
.faces {
  gap: 0;
}
.face {
  display: grid;
  place-items: center;
  width: 31px;
  height: 31px;
  margin-left: -4px;
  border-radius: 50%;
  background: #e5eaff;
  color: #3855c9;
  border: 2px solid white;
  font-size: 13px;
}
</style>
