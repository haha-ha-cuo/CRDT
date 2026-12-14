import { computed, onBeforeUnmount, ref, shallowRef } from 'vue'
import * as Y from 'yjs'
import { address, columnCount, rowCount } from './cells.js'
import { calculate, display } from './formulas.js'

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
  return { snapshot, styles, matrix, format, canUndo, canRedo, step, commit, paste, clear }
}
