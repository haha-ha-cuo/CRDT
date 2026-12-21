<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { NDropdown, NPopover, useMessage } from 'naive-ui'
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
import { referenceSlot } from '../../spreadsheet/formulas.js'
import {
  fillRegion,
  functionTarget,
  references,
  region,
  useSheet,
} from '../../spreadsheet/sheet.js'

const props = defineProps({
  entry: { type: Object, required: true },
  readonly: Boolean,
  peers: Array,
})
const emit = defineEmits(['cursor'])
const message = useMessage()
const active = ref({ row: 1, col: 1 })
const end = ref(null)
const sheet = ref(null)
const clipboard = ref(null)
const formula = ref(null)
const cellDraft = ref(null)
const formulaDraft = ref(null)
const zoom = ref(100)
const searchInput = ref(null)
const searchMode = ref('')
const query = ref('')
const match = ref(0)
const dragging = ref('')
const preview = ref(null)
let referenceStart
let slot
let composingFromSelection = false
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
const {
  snapshot,
  styles,
  matrix,
  format,
  canUndo,
  canRedo,
  step,
  commit,
  paste,
  clear,
  fill,
  summary,
} = useSheet(props.entry, () => props.readonly)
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
const selection = computed(() => region(active.value, end.value || active.value, rows.value))
const selected = computed(() => new Set(selection.value.keys.flat()))
const highlighted = computed(() => new Set(preview.value?.keys.flat()))
const range = computed(() => references(selection.value) || current.value)
const stats = computed(() => (selected.value.size > 1 ? summary(selected.value) : ''))
const editing = computed(() => cellDraft.value !== null || formulaDraft.value !== null)
const collaborators = computed(() => {
  const names = new Map()
  for (const { cell, name } of props.peers) {
    names.set(cell, names.has(cell) ? `${names.get(cell)}、${name}` : name)
  }
  return names
})

function save() {
  const draft = cellDraft.value ?? formulaDraft.value
  cancelDrag()
  cellDraft.value = formulaDraft.value = null
  if (draft !== null) commit(current.value, draft)
}
function pause() {
  if (props.readonly || !editing.value) return
  const value = cellDraft.value ?? formulaDraft.value
  // Removing the focused input can fire blur. Keep this edit out of the shared document.
  cellDraft.value = formulaDraft.value = null
  return { ...active.value, value }
}
function resume({ row, col, value }) {
  if (props.readonly) return
  active.value = { row, col }
  edit(value)
}
defineExpose({ save, pause, resume })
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
  nextTick(() => {
    const target = props.readonly ? '.current .cell-button' : '.cell-editor'
    sheet.value?.querySelector(target)?.focus()
  })
}
function jump(row, col, extend = false) {
  if (!rows.value.includes(row) || col < 1 || col > columnCount) return false
  select(row, col, extend)
  focusCell()
  return true
}
function begin(event, item) {
  if (event.button !== 0) return
  if (event.pointerType === 'mouse') event.preventDefault()
  const input = document.activeElement
  if (!props.readonly && (input === formula.value || input.classList.contains('cell-editor'))) {
    slot = referenceSlot(input.value, input.selectionStart, input.selectionEnd)
    if (slot) {
      event.preventDefault()
      referenceStart = item
      dragging.value = 'reference'
      extendDrag(item)
      return
    }
  }
  select(item.row, item.col, event.shiftKey)
  if (event.pointerType === 'mouse') dragging.value = 'select'
  focusCell()
}
function extendDrag(item) {
  if (dragging.value === 'select') {
    end.value = { row: item.row, col: item.col }
  } else if (dragging.value === 'fill') {
    preview.value = fillRegion(selection.value, item, rows.value)
  } else if (dragging.value === 'reference') {
    preview.value = region(referenceStart, item, rows.value)
    const draft = cellDraft.value === null ? formulaDraft : cellDraft
    draft.value = slot.before + references(preview.value) + slot.after
    const input = document.activeElement
    const from = slot.before.length
    const to = draft.value.length - slot.after.length
    nextTick(() => input.setSelectionRange(from, to))
  }
}
function cancelDrag() {
  dragging.value = ''
  preview.value = null
}
function stopDrag() {
  if (dragging.value === 'fill' && preview.value) {
    const source = selection.value
    const target = preview.value
    fill(source, target)
    active.value = {
      row: Math.min(source.top, target.top),
      col: Math.min(source.left, target.left),
    }
    end.value = {
      row: Math.max(source.bottom, target.bottom),
      col: Math.max(source.right, target.right),
    }
    focusCell()
  }
  if (dragging.value !== 'reference') preview.value = null
  dragging.value = ''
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
  let formulaRange = ''
  if (selected.value.size > 1) {
    const target = functionTarget(selection.value, rows.value, snapshot.value)
    if (!target) return message.warning('选区下方和右侧没有空位，请先选择结果单元格')
    formulaRange = range.value
    select(target.row, target.col)
  } else {
    const { row, col } = active.value
    if (row > 1)
      formulaRange = references(region({ row: 1, col }, { row: row - 1, col }, rows.value))
  }
  formulaDraft.value = `=${name}(${formulaRange})`
  nextTick(() => {
    formula.value.focus()
    formula.value.setSelectionRange(name.length + 2, formulaDraft.value.length - 1)
  })
}
function changeFormula(event) {
  cancelDrag()
  formulaDraft.value = event.target.value
}
function changeCell(event) {
  if (cellDraft.value === null) end.value = null
  cancelDrag()
  cellDraft.value = event.target.value
}
function finishComposition(event) {
  if (composingFromSelection && !event.data && !event.target.value) cellDraft.value = null
  composingFromSelection = false
}
function editKeys(event) {
  if (event.isComposing || event.keyCode === 229) return
  const { row, col } = active.value
  if (preview.value && /^[),+\-*/^&]$/.test(event.key) && !event.ctrlKey && !event.metaKey) {
    const input = event.target
    const caret = input.selectionEnd
    const skipClosing = event.key === ')' && input.value[caret] === ')'
    if (skipClosing) event.preventDefault()
    input.setSelectionRange(caret + Number(skipClosing), caret + Number(skipClosing))
    cancelDrag()
    return
  }
  if (event.key === 'Escape') {
    event.preventDefault()
    cancelDrag()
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
  if (event.isComposing || event.keyCode === 229 || event.altKey) return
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
  }
}
function gridClipboard(event) {
  const target = event.target
  if (!rows.value.length || document.querySelector('.n-modal') || event.defaultPrevented)
    return false
  return (
    target === clipboard.value ||
    (target.classList.contains('cell-editor') && cellDraft.value === null) ||
    target === document.body ||
    (target.closest('.spreadsheet') &&
      !target.closest('input, textarea, select, [contenteditable]'))
  )
}
function pasteCells(event) {
  if (!gridClipboard(event) || props.readonly) return
  const text = event.clipboardData.getData('text/plain')
  event.preventDefault()
  if (text) paste(text, rows.value.slice(rows.value.indexOf(active.value.row)), active.value.col)
  focusCell()
}
function selectionText() {
  return selection.value.keys
    .map((line) =>
      line
        .map((key) => {
          const col = key.charCodeAt(0) - 65
          return matrix.value[Number(key.slice(1)) - 1].items[col].text
        })
        .join('\t'),
    )
    .join('\n')
}
function copyCells(event) {
  if (!gridClipboard(event)) return
  event.preventDefault()
  event.clipboardData.setData('text/plain', selectionText())
  focusCell()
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
  if (event.key === 'Escape' && dragging.value === 'fill') cancelDrag()
  if (!(event.ctrlKey || event.metaKey) || event.altKey || event.isComposing) return
  const key = event.key.toLowerCase()
  if (key === 'f' && !event.target.closest('.n-modal')) {
    event.preventDefault()
    search('find')
  } else if ((key === 'c' || key === 'v') && gridClipboard(event)) {
    if (key === 'v' && props.readonly) return
    // Give the native clipboard shortcut a text selection, including on HTTP origins.
    clipboard.value.value = key === 'c' ? selectionText() : ''
    clipboard.value.focus({ preventScroll: true })
    clipboard.value.select()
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
    if (value) {
      cancelDrag()
      cellDraft.value = formulaDraft.value = null
    }
  },
)
onMounted(() => {
  window.addEventListener('keydown', shortcut)
  document.addEventListener('copy', copyCells)
  document.addEventListener('paste', pasteCells)
  window.addEventListener('pointerup', stopDrag)
  window.addEventListener('pointercancel', cancelDrag)
  window.addEventListener('blur', cancelDrag)
  window.addEventListener('pagehide', save)
  window.addEventListener('popstate', save)
  focusCell()
})
onBeforeUnmount(() => {
  window.removeEventListener('keydown', shortcut)
  document.removeEventListener('copy', copyCells)
  document.removeEventListener('paste', pasteCells)
  window.removeEventListener('pointerup', stopDrag)
  window.removeEventListener('pointercancel', cancelDrag)
  window.removeEventListener('blur', cancelDrag)
  window.removeEventListener('pagehide', save)
  window.removeEventListener('popstate', save)
})
</script>

<template>
  <div class="spreadsheet">
    <textarea
      ref="clipboard"
      class="clipboard"
      tabindex="-1"
      aria-label="表格剪贴板"
      @keyup="focusCell"
    />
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
        :disabled="readonly || !rows.length"
        :options="functions"
        @select="insertFunction"
      >
        <button
          class="icon-btn"
          title="插入函数"
          aria-label="插入函数"
          :disabled="readonly || !rows.length"
        >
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
      <span class="truncate" :title="range">{{ range }}</span>
      <label for="formula" title="公式或值"><FunctionSquare /></label>
      <input
        id="formula"
        ref="formula"
        aria-label="公式或值"
        autocomplete="off"
        spellcheck="false"
        :readonly="readonly || !rows.length"
        :value="formulaDraft ?? cellDraft ?? raw"
        @input="changeFormula"
        @keydown="editKeys"
        @blur="save"
      />
      <small v-if="editing && (formulaDraft ?? cellDraft)?.startsWith('=')" class="muted">
        拖选单元格引用 · Enter 确认 · Esc 取消
      </small>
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
              :class="{ highlighted: col >= selection.left && col <= selection.right }"
            >
              {{ columnLabel(col) }}
            </th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="{ row, items } in visible" :key="row">
            <th scope="row" :class="{ highlighted: selection.rows.includes(row) }">
              <button :aria-label="`选择第 ${row} 行`" @click="selectRow(row)">{{ row }}</button>
            </th>
            <td
              v-for="item in items"
              :key="item.key"
              :class="{
                selected: selected.has(item.key),
                preview: highlighted.has(item.key),
                current: current === item.key,
                peer: collaborators.has(item.key),
                found: term && item.search.includes(term),
              }"
              :title="collaborators.get(item.key)"
              @pointerenter="extendDrag(item)"
            >
              <!-- Keep focus on a native input before the first IME keystroke. -->
              <input
                v-if="!readonly && current === item.key"
                :value="cellDraft ?? ''"
                class="cell-editor"
                :class="{ idle: cellDraft === null }"
                :aria-label="
                  cellDraft === null ? `${item.key} ${item.text}`.trim() : `编辑 ${item.key}`
                "
                autocomplete="off"
                spellcheck="false"
                @compositionstart="composingFromSelection = cellDraft === null"
                @compositionend="finishComposition"
                @input="changeCell"
                @keydown="cellDraft === null ? cellKeys($event) : editKeys($event)"
                @blur="cellDraft !== null && save()"
              />
              <button
                v-if="cellDraft === null || current !== item.key"
                class="cell-button"
                :data-address="item.key"
                :style="item.css"
                :aria-label="`${item.key} ${item.text}`.trim()"
                :tabindex="readonly && current === item.key ? 0 : -1"
                @pointerdown="begin($event, item)"
                @click="!$event.detail && select(row, item.col)"
                @dblclick="edit()"
                @keydown="cellKeys"
              >
                {{ item.text }}
              </button>
              <button
                v-if="
                  !readonly && !editing && row === selection.bottom && item.col === selection.right
                "
                class="fill-handle"
                title="拖动填充"
                aria-label="拖动填充"
                tabindex="-1"
                @pointerdown.left.prevent.stop="dragging = 'fill'"
              ></button>
            </td>
          </tr>
        </tbody>
      </table>
      <p v-if="!visible.length" class="muted">无匹配行</p>
    </div>
    <footer class="row">
      <span class="tab row"><Table2 />{{ worksheetName }}</span>
      <span class="grow"></span>
      <span v-if="stats" class="stats">{{ stats }}</span>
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
