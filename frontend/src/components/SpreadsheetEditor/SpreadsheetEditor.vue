<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { NDropdown, NPopover } from 'naive-ui'
import {
  Undo2,
  Redo2,
  Bold,
  Italic,
  Underline,
  AlignLeft,
  AlignCenter,
  AlignRight,
  Eraser,
  PaintBucket,
  Search,
  Funnel,
  ChevronUp,
  ChevronDown,
  X,
  Minus,
  Plus,
  Table2,
  FunctionSquare,
  Sigma,
} from '@lucide/vue'
import {
  address,
  columnCount,
  columnLabel,
  rowCount,
  worksheetName,
} from '../../spreadsheet/cells.js'
import { useSheet } from '../../spreadsheet/sheet.js'

const props = defineProps({
  entry: { type: Object, required: true },
  readonly: Boolean,
  peers: Array,
})
const emit = defineEmits(['cursor'])
const active = ref({ row: 1, col: 1 })
const end = ref(null)
const sheet = ref(null)
const formula = ref(null)
const cellDraft = ref(null)
const formulaDraft = ref(null)
const zoom = ref(100)
const searchInput = ref(null)
const searchMode = ref('')
const query = ref('')
const match = ref(0)
const dragging = ref(false)
const current = computed(() => address(active.value.row, active.value.col))
const textTools = [
  ['bold', Bold, '加粗'],
  ['italic', Italic, '斜体'],
  ['underline', Underline, '下划线'],
]
const alignment = [
  ['left', AlignLeft, '左对齐'],
  ['center', AlignCenter, '居中对齐'],
  ['right', AlignRight, '右对齐'],
]
const fills = ['#ffffff', '#f3f4f6', '#edf1ff', '#ffe9ea', '#ffefc6', '#d8f5e7', '#eadfff']
const functions = ['SUM', 'AVERAGE', 'MAX', 'MIN', 'COUNT'].map((key) => ({ key, label: key }))
const { snapshot, styles, matrix, format, canUndo, canRedo, step, commit, paste, clear } = useSheet(
  props.entry,
  () => props.readonly,
)
const raw = computed(() => snapshot.value.get(current.value) ?? '')
const style = computed(() => styles.value.get(current.value) ?? {})
const term = computed(() => query.value.trim().toLowerCase())
const matches = computed(() =>
  term.value
    ? matrix.value.flatMap(({ items }) => items.filter((item) => item.search.includes(term.value)))
    : [],
)
const visible = computed(() => {
  if (searchMode.value !== 'filter' || !term.value) return matrix.value
  const rows = new Set(matches.value.map((item) => item.row))
  return matrix.value.filter(({ row }) => rows.has(row))
})
const rows = computed(() => visible.value.map((item) => item.row))
const selection = computed(() => {
  const start = active.value
  const last = end.value || start
  const min = Math.min(start.col, last.col)
  const width = Math.abs(start.col - last.col) + 1
  return rows.value
    .filter((row) => row >= Math.min(start.row, last.row) && row <= Math.max(start.row, last.row))
    .map((r) => Array.from({ length: width }, (_, i) => address(r, min + i)))
})
const selected = computed(() => new Set(selection.value.flat()))
const range = computed(() =>
  selected.value.size > 1
    ? `${selection.value[0][0]}:${selection.value.at(-1).at(-1)}`
    : current.value,
)
const collaborators = computed(() => new Map(props.peers.map((p) => [p.cell, p.name])))

function save() {
  const draft = cellDraft.value ?? formulaDraft.value
  cellDraft.value = formulaDraft.value = null
  if (draft !== null) commit(current.value, draft)
}
defineExpose({ save })
function select(row, col, extend = false) {
  save()
  if (extend) end.value = { row, col }
  else {
    active.value = { row, col }
    end.value = null
  }
}
function selectRow(row) {
  select(row, 1)
  end.value = { row, col: columnCount }
  focusCell()
}
function focusCell() {
  nextTick(() => sheet.value?.querySelector(`[data-address="${current.value}"]`)?.focus())
}
function jump(row, col, extend = false) {
  if (!rows.value.includes(row) || col < 1 || col > columnCount) return false
  select(row, col, extend)
  focusCell()
  return true
}
function begin(event, item) {
  if (event.button !== 0) return
  select(item.row, item.col, event.shiftKey)
  dragging.value = event.pointerType === 'mouse'
  focusCell()
}
function stopDrag() {
  dragging.value = false
}
async function edit(value = raw.value) {
  if (props.readonly) return
  end.value = null
  cellDraft.value = value
  await nextTick()
  const input = sheet.value?.querySelector('.cell-editor')
  input?.focus()
  input?.setSelectionRange(value.length, value.length)
}
function toggle(property) {
  format(selected.value, property, !style.value[property])
}
function insertFunction(name) {
  const { row, col } = active.value
  const prev = address(row - 1, col)
  const formulaRange = row > 1 ? `${columnLabel(col)}1:${prev}` : ''
  formulaDraft.value = `=${name}(${formulaRange})`
  nextTick(() => {
    formula.value.focus()
    formula.value.setSelectionRange(name.length + 2, formulaDraft.value.length - 1)
  })
}
function editKeys(event) {
  if (event.isComposing) return
  const { row, col } = active.value
  if (event.key === 'Escape') {
    event.preventDefault()
    cellDraft.value = formulaDraft.value = null
    focusCell()
  } else if (event.key === 'Enter' || event.key === 'Tab') {
    event.preventDefault()
    const delta = event.shiftKey ? -1 : 1
    save()
    if (event.key === 'Enter') {
      if (!jump(rows.value[rows.value.indexOf(row) + delta], col)) focusCell()
    } else if (!jump(row, col + delta)) focusCell()
  }
}
function cellKeys(event) {
  if (event.isComposing || event.altKey) return
  if (event.ctrlKey || event.metaKey) {
    const key = event.key.toLowerCase()
    if (['z', 'y', 'b', 'i', 'u'].includes(key)) {
      event.preventDefault()
      if (key === 'z' || key === 'y') step(event.shiftKey || key === 'y')
      else toggle({ b: 'bold', i: 'italic', u: 'underline' }[key])
    }
    return
  }
  const extend = event.shiftKey && event.key.startsWith('Arrow')
  const { row, col } = (extend && end.value) || active.value
  const index = rows.value.indexOf(row)
  const moves = {
    ArrowUp: [rows.value[index - 1], col],
    ArrowDown: [rows.value[index + 1], col],
    ArrowLeft: [row, col - 1],
    ArrowRight: [row, col + 1],
    Tab: [row, col + (event.shiftKey ? -1 : 1)],
  }
  if (Object.hasOwn(moves, event.key)) {
    if (jump(...moves[event.key], extend)) event.preventDefault()
  } else if (event.key === 'Enter' || event.key === 'F2') {
    event.preventDefault()
    edit()
  } else if (event.key === 'Delete' || event.key === 'Backspace') {
    event.preventDefault()
    clear(selected.value)
  } else if (event.key.length === 1 && !props.readonly) {
    event.preventDefault()
    edit(event.key)
  }
}
function pasteCells(event) {
  const text = event.clipboardData.getData('text/plain')
  if (text) paste(text, rows.value.slice(rows.value.indexOf(active.value.row)), active.value.col)
}
function copyCells(event) {
  const text = selection.value
    .map((line) =>
      line
        .map((key) => {
          const col = key.charCodeAt(0) - 65
          return matrix.value[Number(key.slice(1)) - 1].items[col].text
        })
        .join('\t'),
    )
    .join('\n')
  event.clipboardData.setData('text/plain', text)
}
function search(mode) {
  searchMode.value = mode
  if (!mode) {
    query.value = ''
    focusCell()
  } else {
    nextTick(() => {
      searchInput.value?.focus()
      searchInput.value?.select()
    })
  }
}
function find(delta) {
  const hits = matches.value
  if (!hits.length) return
  match.value = (match.value + delta + hits.length) % hits.length
  const { row, col, key } = hits[match.value]
  select(row, col)
  nextTick(() =>
    sheet.value
      ?.querySelector(`[data-address="${key}"]`)
      ?.scrollIntoView({ block: 'nearest', inline: 'nearest' }),
  )
}
function shortcut(event) {
  if (
    (event.ctrlKey || event.metaKey) &&
    event.key.toLowerCase() === 'f' &&
    !event.target.closest('.n-modal')
  ) {
    event.preventDefault()
    search('find')
  }
}
watch([term, searchMode], () => {
  match.value = 0
  if (term.value) find(0)
})
watch(rows, (list) => {
  if (list.length && !list.includes(active.value.row)) select(list[0], 1)
})
watch(current, (value) => emit('cursor', value))
watch(
  () => props.readonly,
  (value) => {
    if (value) cellDraft.value = formulaDraft.value = null
  },
)
onMounted(() => {
  window.addEventListener('keydown', shortcut)
  window.addEventListener('pointerup', stopDrag)
  window.addEventListener('pointercancel', stopDrag)
  window.addEventListener('pagehide', save)
  window.addEventListener('popstate', save)
  focusCell()
})
onBeforeUnmount(() => {
  window.removeEventListener('keydown', shortcut)
  window.removeEventListener('pointerup', stopDrag)
  window.removeEventListener('pointercancel', stopDrag)
  window.removeEventListener('pagehide', save)
  window.removeEventListener('popstate', save)
})
</script>

<template>
  <div class="spreadsheet">
    <div class="toolbar row">
      <button
        class="icon-btn"
        aria-label="撤销"
        title="撤销"
        :disabled="readonly || !canUndo"
        @click="step(false)"
      >
        <Undo2 />
      </button>
      <button
        class="icon-btn"
        aria-label="重做"
        title="重做"
        :disabled="readonly || !canRedo"
        @click="step(true)"
      >
        <Redo2 />
      </button>
      <i />
      <select
        :value="style.type || ''"
        :disabled="readonly"
        aria-label="数据格式"
        title="数据格式"
        @change="format(selected, 'type', $event.target.value)"
      >
        <option value="">常规</option>
        <option value="text">文本</option>
        <option value="int">整数</option>
        <option value="float">浮点数</option>
      </select>
      <i />
      <button
        v-for="[key, icon, label] in textTools"
        :key="key"
        class="icon-btn"
        :class="{ on: style[key] }"
        :title="label"
        :aria-label="label"
        :disabled="readonly"
        @click="toggle(key)"
      >
        <component :is="icon" />
      </button>
      <n-popover trigger="click" :disabled="readonly">
        <template #trigger
          ><button class="icon-btn" title="填充颜色" aria-label="填充颜色" :disabled="readonly">
            <PaintBucket /></button
        ></template>
        <div class="row">
          <button
            v-for="color in fills"
            :key="color"
            class="swatch"
            :style="{ background: color }"
            :aria-label="color"
            @click="format(selected, 'fill', color)"
          ></button>
        </div>
      </n-popover>
      <i />
      <button
        v-for="[key, icon, label] in alignment"
        :key="key"
        class="icon-btn"
        :class="{ on: style.align === key }"
        :title="label"
        :aria-label="label"
        :disabled="readonly"
        @click="format(selected, 'align', key)"
      >
        <component :is="icon" />
      </button>
      <button
        class="icon-btn"
        title="清除格式"
        aria-label="清除格式"
        :disabled="readonly"
        @click="format(selected)"
      >
        <Eraser />
      </button>
      <i />
      <n-dropdown
        trigger="click"
        :disabled="readonly"
        :options="functions"
        @select="insertFunction"
      >
        <button class="icon-btn" title="插入函数" aria-label="插入函数" :disabled="readonly">
          <Sigma />
        </button>
      </n-dropdown>
      <span class="grow"></span>
      <div class="row">
        <button
          class="icon-btn"
          :class="{ on: searchMode === 'filter' }"
          title="筛选"
          aria-label="筛选"
          @click="search(searchMode === 'filter' ? '' : 'filter')"
        >
          <Funnel />
        </button>
        <button
          class="icon-btn"
          :class="{ on: searchMode === 'find' }"
          title="查找"
          aria-label="查找"
          @click="search(searchMode === 'find' ? '' : 'find')"
        >
          <Search />
        </button>
      </div>
    </div>
    <div class="formula-bar row">
      <span>{{ range }}</span>
      <label for="formula" title="公式或值"><FunctionSquare /></label>
      <input
        id="formula"
        ref="formula"
        aria-label="公式或值"
        autocomplete="off"
        spellcheck="false"
        :readonly="readonly || !rows.length"
        :value="formulaDraft ?? cellDraft ?? raw"
        @input="formulaDraft = $event.target.value"
        @keydown="editKeys"
        @blur="save"
      />
    </div>
    <div v-if="searchMode" class="find-bar row">
      <component :is="searchMode === 'filter' ? Funnel : Search" />
      <input
        ref="searchInput"
        v-model="query"
        :placeholder="searchMode === 'filter' ? '筛选行' : '查找内容'"
        @keydown.enter="find($event.shiftKey ? -1 : 1)"
        @keydown.esc="search('')"
      />
      <span>{{
        searchMode === 'find'
          ? `${matches.length ? match + 1 : 0} / ${matches.length}`
          : `${visible.length} 行`
      }}</span>
      <template v-if="searchMode === 'find'">
        <button class="icon-btn" aria-label="上一处" :disabled="!matches.length" @click="find(-1)">
          <ChevronUp />
        </button>
        <button class="icon-btn" aria-label="下一处" :disabled="!matches.length" @click="find(1)">
          <ChevronDown />
        </button>
      </template>
      <button class="icon-btn" aria-label="关闭" @click="search('')"><X /></button>
    </div>
    <div ref="sheet" class="grid-scroll">
      <table class="grid" aria-label="Excel 工作表" :style="{ zoom: zoom / 100 }">
        <thead>
          <tr>
            <td></td>
            <th
              v-for="col in columnCount"
              :key="col"
              scope="col"
              :class="{ highlighted: active.col === col }"
            >
              {{ columnLabel(col) }}
            </th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="{ row, items } in visible" :key="row">
            <th scope="row" :class="{ highlighted: active.row === row }">
              <button :aria-label="`选择第 ${row} 行`" @click="selectRow(row)">{{ row }}</button>
            </th>
            <td
              v-for="item in items"
              :key="item.key"
              :class="{
                selected: selected.has(item.key),
                current: current === item.key,
                peer: collaborators.has(item.key),
                found: term && item.search.includes(term),
              }"
              :title="collaborators.get(item.key)"
            >
              <input
                v-if="cellDraft !== null && current === item.key"
                v-model="cellDraft"
                class="cell-editor"
                :aria-label="`编辑 ${item.key}`"
                autocomplete="off"
                spellcheck="false"
                @keydown="editKeys"
                @blur="save"
              />
              <button
                v-else
                class="cell-button"
                :data-address="item.key"
                :style="item.css"
                :aria-label="`${item.key} ${item.text}`.trim()"
                :tabindex="current === item.key ? 0 : -1"
                @pointerdown="begin($event, item)"
                @pointerenter="dragging && select(row, item.col, true)"
                @click="!$event.detail && select(row, item.col)"
                @dblclick="edit()"
                @keydown="cellKeys"
                @paste.prevent="pasteCells"
                @copy.prevent="copyCells"
              >
                {{ item.text }}
              </button>
            </td>
          </tr>
        </tbody>
      </table>
      <p v-if="!visible.length" class="muted">无匹配行</p>
    </div>
    <footer class="row">
      <span class="tab row"><Table2 />{{ worksheetName }}</span>
      <span class="grow"></span>
      <span v-if="selected.size > 1" class="muted">{{ selected.size }} 个单元格</span>
      <button class="icon-btn" aria-label="缩小" :disabled="zoom <= 60" @click="zoom -= 10">
        <Minus />
      </button>
      <button title="重置缩放" @click="zoom = 100">{{ zoom }}%</button>
      <button class="icon-btn" aria-label="放大" :disabled="zoom >= 180" @click="zoom += 10">
        <Plus />
      </button>
    </footer>
  </div>
</template>

<style scoped src="./SpreadsheetEditor.css"></style>
