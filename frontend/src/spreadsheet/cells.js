export const rowCount = 40
export const columnCount = 16
export const worksheetName = 'Sheet1'

export function columnLabel(column) {
  return String.fromCharCode(64 + column)
}

export function address(row, column) {
  return `${columnLabel(column)}${row}`
}

export function formulaFor(raw) {
  return raw?.startsWith('=') ? raw.slice(1) : ''
}

export function literal(raw, type) {
  if (!raw) return null
  if (raw.startsWith("'")) return raw.slice(1)
  if (type === 'text') return raw
  if (/^true$/i.test(raw)) return true
  if (/^false$/i.test(raw)) return false
  if (/^[+-]?(?:\d+(?:\.\d*)?|\.\d+)(?:e[+-]?\d+)?$/i.test(raw) && Number.isFinite(Number(raw))) {
    return type === 'int' ? Math.trunc(Number(raw)) : Number(raw)
  }
  return raw
}

export function workbookRows(cells, formats) {
  return Array.from({ length: rowCount }, (_, row) =>
    Array.from({ length: columnCount }, (_, col) => {
      const key = address(row + 1, col + 1)
      const raw = cells.get(key)
      const formula = formulaFor(raw)
      const style = formats?.get(key)
      const value = formula || literal(raw, style?.type)
      if (!style && !formula) return value
      return {
        value,
        type: formula ? 'Formula' : value?.constructor,
        fontWeight: style?.bold ? 'bold' : undefined,
        fontStyle: style?.italic ? 'italic' : undefined,
        textDecoration: style?.underline ? { underline: true } : undefined,
        backgroundColor: style?.fill,
        align: style?.align,
        format:
          formula || typeof value === 'number' || style?.type === 'text'
            ? { int: '0', float: '0.00', text: '@' }[style?.type]
            : undefined,
      }
    }),
  )
}
