<script setup>
import { computed, onMounted, ref, shallowRef } from 'vue'
import { NModal, NInput, NButton, NSpin, useDialog, useMessage } from 'naive-ui'
import {
  RotateCcw,
  History,
  RefreshCw,
  ChevronLeft,
  ChevronRight,
  FunctionSquare,
} from '@lucide/vue'
import { columnCount, columnLabel } from '../../spreadsheet/cells.js'
import { sheetMatrix } from '../../spreadsheet/sheet.js'

const props = defineProps({ doc: Object, user: Object })
const emit = defineEmits(['close'])
const dialog = useDialog()
const message = useMessage()
const api = props.doc.versions
const title = ref('')
const page = shallowRef(null)
const selected = shallowRef(null)
const preview = shallowRef(null)
const matrix = computed(() =>
  preview.value ? sheetMatrix(preview.value.cells, preview.value.formats) : [],
)
const cell = ref('A1')
const busy = ref('')
const error = ref('')
const date = new Intl.DateTimeFormat('zh-CN', {
  dateStyle: 'short',
  timeStyle: 'medium',
  hour12: false,
})
const author = (version) => (version.userId === props.user.userId ? '我' : version.creatorNickname)

async function run(kind, operation) {
  if (busy.value) return
  busy.value = kind
  error.value = ''
  try {
    await operation()
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = ''
  }
}

async function select(version) {
  selected.value = version
  preview.value = null
  cell.value = 'A1'
  if (version) preview.value = await api.preview(version.versionId)
}

async function list(number, preferred) {
  page.value = await api.list(number)
  const items = page.value.items
  await select(items.find((item) => item.versionId === preferred) || items[0])
}

function load(number = 1) {
  run('load', () => list(number))
}
onMounted(() => load())

function save() {
  run('save', async () => {
    const saved = await api.save(title.value.trim() || `版本 ${(page.value?.total || 0) + 1}`)
    title.value = ''
    message.success('版本已保存')
    await list(1, saved.versionId)
  })
}

function restore() {
  if (!preview.value || props.doc.role !== 'owner' || busy.value) return
  const version = selected.value
  dialog.create({
    title: '恢复版本',
    content: `恢复到「${version.name}」（${date.format(new Date(version.createdAt))}）？系统会先备份当前已保存的内容和格式。所有协作者将重新加载表格，未提交的输入不会带入恢复后的版本。`,
    positiveText: '确认恢复',
    negativeText: '取消',
    onPositiveClick: () =>
      run('restore', async () => {
        await api.restore(version.versionId)
        message.success('已恢复版本，并保存了恢复前备份')
      }),
  })
}
</script>

<template>
  <n-modal
    :show="true"
    preset="card"
    class="panel"
    style="width: min(1050px, calc(100vw - 48px))"
    :closable="!busy"
    :mask-closable="!busy"
    :close-on-esc="!busy"
    @update:show="emit('close')"
  >
    <template #header
      ><div class="row heading">
        <History />版本历史<span class="truncate muted">{{ doc.title }}</span>
      </div></template
    >
    <div class="stack">
      <form v-if="doc.role !== 'view'" class="row" @submit.prevent="save">
        <n-input
          class="grow"
          v-model:value="title"
          :maxlength="120"
          placeholder="版本名称（可选）"
          :input-props="{ 'aria-label': '版本名称' }"
          :disabled="!!busy"
        />
        <n-button type="primary" attr-type="submit" :loading="busy === 'save'" :disabled="!!busy"
          >保存版本</n-button
        >
      </form>
      <div v-if="error" role="alert" class="row danger">
        {{ error }}<button class="btn" @click="load(page?.page)">重试</button>
      </div>
      <div class="history">
        <aside>
          <div class="row bar">
            <strong class="grow">全部版本{{ page ? ' · ' + page.total : '' }}</strong>
            <button
              class="icon-btn"
              title="刷新版本列表"
              aria-label="刷新版本列表"
              :disabled="!!busy"
              @click="load()"
            >
              <RefreshCw />
            </button>
          </div>
          <div class="entries" :key="page?.page">
            <button
              v-for="version in page?.items"
              :key="version.versionId"
              class="entry"
              :aria-pressed="selected?.versionId === version.versionId"
              :disabled="!!busy"
              @click="run('load', () => select(version))"
            >
              <strong class="truncate" :title="version.name">{{ version.name }}</strong>
              <small class="row"
                ><span class="truncate" :title="version.creatorNickname">{{ author(version) }}</span
                ><time>{{ date.format(new Date(version.createdAt)) }}</time></small
              >
            </button>
          </div>
          <div v-if="page && page.total > page.pageSize" class="row pagination">
            <button
              class="icon-btn"
              aria-label="上一页"
              :disabled="!!busy || page.page === 1"
              @click="load(page.page - 1)"
            >
              <ChevronLeft />
            </button>
            <small>{{ page.page }} / {{ Math.ceil(page.total / page.pageSize) }}</small>
            <button
              class="icon-btn"
              aria-label="下一页"
              :disabled="!!busy || page.page * page.pageSize >= page.total"
              @click="load(page.page + 1)"
            >
              <ChevronRight />
            </button>
          </div>
        </aside>
        <section v-if="busy === 'load' || !preview" class="empty muted">
          <n-spin v-if="busy" aria-label="正在加载版本" />
          <template v-else><History />{{ error ? '暂时无法预览' : '暂无历史版本' }}</template>
        </section>
        <section v-else>
          <div class="row bar">
            <strong class="truncate" :title="selected.name">{{ selected.name }}</strong
            ><small class="grow">只读预览</small>
            <button v-if="doc.role === 'owner'" class="btn" :disabled="!!busy" @click="restore">
              <RotateCcw />恢复此版本
            </button>
          </div>
          <div class="row formula">
            <b>{{ cell }}</b
            ><FunctionSquare /><input
              aria-label="历史公式或值"
              class="grow"
              readonly
              :value="preview.cells.get(cell) ?? ''"
            />
          </div>
          <div class="grid" :key="selected.versionId">
            <table aria-label="历史表格预览">
              <thead>
                <tr>
                  <th></th>
                  <th v-for="col in columnCount" :key="col" scope="col">{{ columnLabel(col) }}</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="row in matrix" :key="row.row">
                  <th scope="row">{{ row.row }}</th>
                  <td v-for="item in row.items" :key="item.key">
                    <button
                      :aria-label="'预览 ' + item.key + ' ' + item.text"
                      :title="preview.cells.get(item.key)"
                      :aria-pressed="cell === item.key"
                      :style="item.css"
                      @click="cell = item.key"
                      @focus="cell = item.key"
                    >
                      {{ item.text }}
                    </button>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </section>
      </div>
    </div>
  </n-modal>
</template>

<style scoped>
.heading {
  max-width: calc(100vw - 145px);
}
.heading span {
  font-size: 14px;
  font-weight: 400;
  max-width: 760px;
}
.stack {
  grid-template-columns: minmax(0, 1fr);
  gap: 12px;
}
.history {
  display: grid;
  grid-template-columns: min(30%, 274px) minmax(0, 1fr);
  height: clamp(300px, 60vh, 610px);
  overflow: hidden;
  border: 1px solid var(--line);
  border-radius: 10px;
}
section,
aside {
  display: flex;
  flex-direction: column;
  min-height: 0;
  min-width: 0;
}
aside {
  border-right: 1px solid var(--line);
}
.bar {
  border-bottom: 1px solid var(--line);
  padding: 0 14px;
  min-height: 52px;
}
.bar .btn {
  height: 32px;
  font-size: 13px;
  padding: 0 10px;
}
.bar small {
  white-space: nowrap;
  min-width: 52px;
}
strong {
  font-weight: 600;
}
.entries {
  overflow: auto;
  flex: 1;
  padding: 6px;
}
.entry {
  display: block;
  width: 100%;
  padding: 10px 12px;
  text-align: left;
  border-radius: 7px;
  margin-bottom: 2px;
}
.entry:hover {
  background: var(--soft);
}
.entry[aria-pressed='true'] {
  background: #eef2ff;
  color: #2c4dc9;
}
.entry strong {
  display: block;
}
.entry small {
  margin-top: 3px;
  justify-content: space-between;
}
time {
  white-space: nowrap;
}
.pagination {
  justify-content: center;
  padding: 4px;
  border-top: 1px solid var(--line);
}
.empty {
  align-items: center;
  justify-content: center;
  gap: 10px;
}
.empty .lucide {
  width: 30px;
  height: 30px;
}
.formula {
  min-height: 36px;
  border-bottom: 1px solid var(--line);
  color: var(--muted);
  font-size: 13px;
}
.formula b {
  min-width: 58px;
  text-align: center;
  border-right: 1px solid var(--line);
}
.formula input {
  border: 0;
  color: var(--ink);
}
.grid {
  overflow: auto;
}
table {
  border-spacing: 0;
  font-size: 13px;
}
th,
td {
  padding: 0;
  border-right: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
}
th {
  position: sticky;
  z-index: 1;
  min-width: 40px;
  background: var(--soft);
  color: var(--muted);
  height: 28px;
  font-size: 12px;
  font-weight: 500;
}
th:first-child {
  left: 0;
}
thead th {
  top: 0;
}
thead th:first-child {
  z-index: 2;
}
td button {
  display: block;
  width: 108px;
  height: 30px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  padding: 0 7px;
}
td button[aria-pressed='true'] {
  outline: 2px solid var(--blue);
  outline-offset: -2px;
}
</style>
