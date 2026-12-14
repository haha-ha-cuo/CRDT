import { computed, onBeforeUnmount, ref, shallowRef } from 'vue'
import * as Y from 'yjs'
import { address, columnCount, literal, rowCount } from './cells.js'
import { calculate, display, shiftFormula } from './formulas.js'

export function region(start, end, visibleRows) {
  const left = Math.min(start.col, end.col)
  const right = Math.max(start.col, end.col)
  const top = Math.min(start.row, end.row)
  const bottom = Math.max(start.row, end.row)
  const rows = visibleRows.filter((row) => row >= top && row <= bottom)
  const keys = rows.map((row) =>
    Array.from({ length: right - left + 1 }, (_, i) => address(row, left + i)),
  )
  return { left, right, top, bottom, rows, keys }
}

export function references({ rows, left, right }) {
  const parts = []
  for (let i = 0; i < rows.length; i++) {
    const from = address(rows[i], left)
    while (rows[i + 1] === rows[i] + 1) i++
    const to = address(rows[i], right)
    parts.push(from === to ? from : `${from}:${to}`)
  }
  return parts.join(',')
}

export function functionTarget({ left, right, top, bottom }, rows, cells) {
  const below = { row: rows[rows.indexOf(bottom) + 1], col: left }
  const beside = { row: top, col: right + 1 }
  const targets = top === bottom ? [beside, below] : [below, beside]
  return targets.find(({ row, col }) => row && col <= columnCount && !cells.has(address(row, col)))
}

export function fillRegion(source, point, rows) {
  const { top, bottom, left, right } = source
  const vertical = Math.max(top - point.row, point.row - bottom)
  const horizontal = Math.max(left - point.col, point.col - right)
  if (vertical <= 0 && horizontal <= 0) return null
  if (vertical >= horizontal) {
    const edge = point.row < top ? rows[rows.indexOf(top) - 1] : rows[rows.indexOf(bottom) + 1]
    return region({ row: edge, col: left }, { row: point.row, col: right }, rows)
  }
  const edge = point.col < left ? left - 1 : right + 1
  return region({ row: top, col: edge }, { row: bottom, col: point.col }, rows)
}

function series(keys, cells, formats) {
  if (keys.length < 2) return null
  const numbers = keys.map((key) => literal(cells.get(key), formats.get(key)?.type))
  if (!numbers.every(Number.isFinite)) return null
  const step = numbers[1] - numbers[0]
  const at = (i) => Number((numbers[0] + step * i).toPrecision(15))
  if (!numbers.every((n, i) => n === at(i))) return null
  return (i) => String(at(i))
}

export function useSheet(entry, readonly) {
  const cells = entry.get('cells')
  const formats = entry.get('formats')
  const origin = Symbol('local edit')
  const history = new Y.UndoManager([cells, formats], {
    trackedOrigins: new Set([origin]),
    captureTimeout: 0,
  })
  const snapshot = shallowRef(new Map(cells))
  const styles = shallowRef(new Map(formats))
  const values = computed(() => calculate(snapshot.value, styles.value))
  const canUndo = ref(false)
  const canRedo = ref(false)
  function refresh() {
    snapshot.value = new Map(cells)
    styles.value = new Map(formats)
  }
  entry.observeDeep(refresh)
  onBeforeUnmount(() => {
    entry.unobserveDeep(refresh)
    history.destroy()
  })

  function change(operation) {
    if (readonly() || entry.get('deleted')) return
    entry.doc.transact(() => {
      operation()
      entry.set('updated', Date.now())
    }, origin)
    canUndo.value = history.canUndo()
    canRedo.value = history.canRedo()
  }

  function step(redo) {
    if (readonly() || !(redo ? canRedo : canUndo).value) return
    if (redo) history.redo()
    else history.undo()
    entry.set('updated', Date.now())
    canUndo.value = history.canUndo()
    canRedo.value = history.canRedo()
  }

  function format(keys, property, value) {
    change(() => {
      for (const key of keys) {
        if (!property) {
          formats.delete(key)
          continue
        }
        const next = { ...formats.get(key) }
        if (value) next[property] = value
        else delete next[property]
        if (Object.keys(next).length) formats.set(key, next)
        else formats.delete(key)
      }
    })
  }

  function write(key, value) {
    if (value === '') cells.delete(key)
    else cells.set(key, value)
  }
  function commit(key, value) {
    if ((cells.get(key) ?? '') !== value) change(() => write(key, value))
  }
  function paste(text, rows, col) {
    const records = text.replace(/\r\n?/g, '\n').replace(/\n$/, '').split('\n')
    change(() => {
      records.slice(0, rows.length).forEach((record, index) => {
        record
          .split('\t')
          .slice(0, columnCount - col + 1)
          .forEach((value, offset) => {
            write(address(rows[index], col + offset), value)
          })
      })
    })
  }
  function clear(keys) {
    change(() => keys.forEach((key) => cells.delete(key)))
  }

  function fill(source, target) {
    const vertical = source.left === target.left
    const backwards = target.top < source.top || target.left < source.left
    const lines = vertical
      ? source.keys[0].map((_, i) => source.keys.map((row) => row[i]))
      : source.keys
    const length = vertical ? target.rows.length : target.right - target.left + 1
    change(() => {
      lines.forEach((keys, line) => {
        const next = series(keys, cells, formats)
        for (let i = 0; i < length; i++) {
          const index = backwards ? i - length : i + keys.length
          const offset = ((index % keys.length) + keys.length) % keys.length
          const from = keys[offset]
          const to = vertical ? target.keys[i][line] : target.keys[line][i]
          const dy = vertical ? target.rows[i] - source.rows[offset] : 0
          const dx = vertical ? 0 : target.left + i - source.left - offset
          write(to, next ? next(index) : shiftFormula(cells.get(from) ?? '', dy, dx))
          if (formats.has(from)) formats.set(to, { ...formats.get(from) })
          else formats.delete(to)
        }
      })
    })
  }

  function summary(keys) {
    const numbers = Array.from(keys, (key) => values.value.get(key)).filter(Number.isFinite)
    if (!numbers.length) return ''
    const sum = numbers.reduce((total, n) => total + n, 0)
    const round = (n) => Number(n.toPrecision(12))
    return `求和 ${round(sum)}　平均值 ${round(sum / numbers.length)}　最小值 ${Math.min(...numbers)}　最大值 ${Math.max(...numbers)}`
  }

  const matrix = computed(() =>
    Array.from({ length: rowCount }, (_, r) => {
      const row = r + 1
      const items = Array.from({ length: columnCount }, (_, c) => {
        const col = c + 1
        const key = address(row, col)
        const value = values.value.get(key)
        const style = styles.value.get(key) || {}
        const text = String(display(value, style.type))
        return {
          row,
          col,
          key,
          text,
          search: `${text}\n${snapshot.value.get(key) || ''}`.toLowerCase(),
          css: {
            fontWeight: style.bold ? 'bold' : undefined,
            fontStyle: style.italic ? 'italic' : undefined,
            textDecoration: style.underline ? 'underline' : undefined,
            textAlign: style.align || (typeof value === 'number' ? 'right' : 'left'),
            backgroundColor: style.fill,
          },
        }
      })
      return { row, items }
    }),
  )
  return {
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
  }
}
