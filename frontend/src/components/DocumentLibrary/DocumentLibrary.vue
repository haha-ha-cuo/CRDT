<script setup>
import { computed, h, nextTick, onMounted, onUnmounted, ref } from 'vue'
import { NDropdown, NModal } from 'naive-ui'
import {
  Search,
  Plus,
  ArrowDown,
  ArrowUp,
  LayoutGrid,
  List,
  ArrowUpRight,
  ChevronRight,
  Ellipsis,
  Star,
  Share2,
  Download,
  Copy,
  Trash2,
  RotateCcw,
  Pencil,
  History,
  FileSpreadsheet,
  FolderOpen,
  Users,
  UserRound,
  Upload,
  X,
  PanelLeftOpen,
} from '@lucide/vue'
import { templates } from '../../spreadsheet/templates.js'
import TemplateArt from '../TemplateArt/TemplateArt.vue'

const props = defineProps({
  documents: Array,
  stars: Array,
  page: String,
  collapsed: Boolean,
  synced: Boolean,
  loading: Boolean,
  error: String,
})
const emit = defineEmits(['open', 'create', 'import', 'action', 'expand', 'reload'])
const search = ref(null)
const query = ref('')
const allTemplates = ref(false)
const grid = ref(false)
const descending = ref(true)
const sortKey = ref('updated')
const isMac = /Mac|iPhone|iPad/.test(navigator.platform)
const trash = computed(() => props.page === '回收站')
const home = computed(() => props.page === '首页' && !query.value.trim())
const heading = computed(() => {
  if (query.value.trim()) return '搜索结果'
  return home.value ? '最近文档' : props.page
})
const visible = computed(() => {
  const match = query.value.trim().toLowerCase()
  return props.documents
    .filter((doc) => {
      if (Boolean(doc.deleted) !== trash.value) return false
      if (match && !doc.title.toLowerCase().includes(match)) return false
      if (props.page === '我的文档') return doc.role === 'owner'
      if (props.page === '与我共享') return doc.role !== 'owner'
      if (props.page === '星标文档') return props.stars.includes(doc.id)
      return true
    })
    .sort((a, b) => {
      const diff =
        sortKey.value === 'title' ? a.title.localeCompare(b.title, 'zh-CN') : a.updated - b.updated
      return descending.value ? -diff : diff
    })
})
function sort(key) {
  descending.value = key === sortKey.value ? !descending.value : key === 'updated'
  sortKey.value = key
}
function actions(doc) {
  const own = doc.role === 'owner'
  const options = trash.value
    ? [
        ['restore', '还原', RotateCcw],
        ['purge', '永久删除', Trash2],
      ]
    : [
        own && ['rename', '重命名', Pencil],
        props.synced && ['duplicate', '创建副本', Copy],
        ['share', own ? '分享' : '文档地址', Share2],
        props.synced && ['versions', '版本历史', History],
        props.synced && ['export', '导出 .xlsx', Download],
        own && ['delete', '移到回收站', Trash2],
      ]
  return options.filter(Boolean).map(([key, label, icon]) => ({
    key,
    label,
    icon: () => h(icon),
    props: ['delete', 'purge'].includes(key) ? { class: 'danger' } : {},
  }))
}
function formatTime(time) {
  const date = new Date(time)
  const today = new Date()
  const yesterday = new Date()
  yesterday.setDate(today.getDate() - 1)
  const clock = date.toTimeString().slice(0, 5)
  if (date.toDateString() === today.toDateString()) return `今天 ${clock}`
  if (date.toDateString() === yesterday.toDateString()) return `昨天 ${clock}`
  return `${date.getFullYear()}/${String(date.getMonth() + 1).padStart(2, '0')}/${String(date.getDate()).padStart(2, '0')}`
}
function create(template) {
  allTemplates.value = false
  emit('create', template)
}
function shortcut(event) {
  if (
    (event.metaKey || event.ctrlKey) &&
    event.key.toLowerCase() === 'k' &&
    !document.querySelector('.n-modal')
  ) {
    event.preventDefault()
    nextTick(() => search.value?.focus())
  }
}
onMounted(() => window.addEventListener('keydown', shortcut))
onUnmounted(() => window.removeEventListener('keydown', shortcut))
</script>

<template>
  <header class="top row">
    <button
      v-if="collapsed"
      class="icon-btn"
      title="展开侧栏"
      aria-label="展开侧栏"
      @click="emit('expand')"
    >
      <PanelLeftOpen />
    </button>
    <label class="search row">
      <Search />
      <input
        ref="search"
        v-model="query"
        class="grow"
        placeholder="搜索文档"
        type="search"
        aria-label="搜索文档"
        @keydown.esc="query = ''"
        @keydown.enter="visible.length && !trash && emit('open', visible[0].id)"
      />
      <button v-if="query" class="icon-btn" aria-label="清空搜索" @click="query = ''"><X /></button>
      <kbd v-else>{{ isMac ? '⌘ K' : 'Ctrl K' }}</kbd>
    </label>
    <div class="spacer"></div>
    <slot />
    <button
      class="btn"
      title="导入表格"
      aria-label="导入表格"
      :disabled="!synced"
      @click="emit('import')"
    >
      <Upload /><span>导入</span>
    </button>
    <button class="btn dark" aria-label="新建文档" :disabled="!synced" @click="emit('create')">
      <Plus /><span>新建文档</span>
    </button>
  </header>
  <div class="body-scroll">
    <div class="content">
      <p v-if="!synced" class="notice" role="status">
        协作服务尚未连接，暂时只能管理文档列表。连接恢复后可新建、导入和编辑表格。
      </p>
      <section v-else-if="home" class="quick">
        <div class="section-head row">
          <h2>快速开始</h2>
          <button class="row more" @click="allTemplates = true">模板库<ChevronRight /></button>
        </div>
        <div class="templates">
          <button
            v-for="t in templates.slice(0, 4)"
            :key="t.id"
            class="template"
            @click="create(t)"
          >
            <div class="art"><TemplateArt :kind="t.id" /></div>
            <span class="row">{{ t.title }}<ArrowUpRight /></span>
          </button>
        </div>
      </section>
      <section>
        <div class="section-head row">
          <h2>{{ heading }}</h2>
          <div class="views row">
            <button
              class="icon-btn"
              :aria-pressed="!grid"
              title="列表视图"
              aria-label="列表视图"
              @click="grid = false"
            >
              <List />
            </button>
            <button
              class="icon-btn"
              :aria-pressed="grid"
              title="网格视图"
              aria-label="网格视图"
              @click="grid = true"
            >
              <LayoutGrid />
            </button>
          </div>
        </div>
        <div v-if="error" class="row danger" role="alert">
          {{ error }}
          <button class="btn" @click="emit('reload')">重试</button>
        </div>
        <div v-if="loading && !visible.length" class="empty" role="status">正在加载文档…</div>
        <div v-else-if="!visible.length && !error" class="empty">
          <FolderOpen />
          <span>{{ query ? '未找到文档' : trash ? '回收站为空' : '暂无文档' }}</span>
        </div>
        <div v-else-if="visible.length" :class="{ tiles: grid }">
          <div v-if="!grid" class="columns labels">
            <button class="row" @click="sort('title')">
              文档名称<component
                v-if="sortKey === 'title'"
                :is="descending ? ArrowDown : ArrowUp"
              />
            </button>
            <span class="owner">所有者</span>
            <button class="row" @click="sort('updated')">
              最近修改<component
                v-if="sortKey === 'updated'"
                :is="descending ? ArrowDown : ArrowUp"
              />
            </button>
          </div>
          <div
            v-for="doc in visible"
            :key="doc.id"
            class="columns item"
            @click="!trash && emit('open', doc.id)"
          >
            <button
              class="title row"
              :title="doc.title"
              :disabled="trash"
              @click.stop="emit('open', doc.id)"
            >
              <span class="file-icon"><FileSpreadsheet /></span>
              <span class="truncate">{{ doc.title }}</span>
              <span v-if="doc.shared" class="row shared-role"
                ><Users class="shared" />{{ doc.role === 'view' ? '仅查看' : '可编辑' }}</span
              >
            </button>
            <span class="owner row"
              ><UserRound /><span class="truncate">{{
                doc.role === 'owner' ? '我' : doc.owner
              }}</span></span
            >
            <time :title="new Date(doc.updated).toLocaleString()">{{
              formatTime(doc.updated)
            }}</time>
            <div class="tools row" @click.stop>
              <button
                v-if="!trash"
                class="icon-btn favorite"
                :aria-pressed="stars.includes(doc.id)"
                :title="stars.includes(doc.id) ? '取消星标' : '添加星标'"
                :aria-label="stars.includes(doc.id) ? '取消星标' : '添加星标'"
                @click="emit('action', 'star', doc)"
              >
                <Star :class="{ starred: stars.includes(doc.id) }" />
              </button>
              <button
                v-else
                class="icon-btn"
                title="还原"
                aria-label="还原"
                @click="emit('action', 'restore', doc)"
              >
                <RotateCcw />
              </button>
              <n-dropdown
                trigger="click"
                placement="bottom-end"
                :options="actions(doc)"
                @select="emit('action', $event, doc)"
              >
                <button class="icon-btn" :aria-label="`${doc.title} 更多操作`" title="更多操作">
                  <Ellipsis />
                </button>
              </n-dropdown>
            </div>
          </div>
        </div>
      </section>
    </div>
  </div>
  <n-modal
    v-if="synced"
    v-model:show="allTemplates"
    preset="card"
    class="panel library-modal"
    title="模板库"
  >
    <div class="templates">
      <button v-for="t in templates" :key="t.id" class="template" @click="create(t)">
        <div class="art"><TemplateArt :kind="t.id" /></div>
        <span class="row">{{ t.title }}<ArrowUpRight /></span>
      </button>
    </div>
  </n-modal>
</template>

<style scoped src="./DocumentLibrary.css"></style>
