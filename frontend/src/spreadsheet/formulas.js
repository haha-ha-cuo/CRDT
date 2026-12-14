import FormulaParser from 'fast-formula-parser'
import lexer from 'fast-formula-parser/grammar/lexing.js'
import { address, columnCount, formulaFor, literal, rowCount, worksheetName } from './cells.js'

const { FormulaError, FormulaHelpers, Types, Address } = FormulaParser

function extreme(compare) {
  return (...args) => {
    let result
    FormulaHelpers.flattenParams(args, Types.NUMBER, true, (value) => {
      if (value instanceof FormulaError) throw value
      if (typeof value === 'number') result = result === undefined ? value : compare(result, value)
    })
    return result ?? 0
  }
}

const functions = { MAX: extreme(Math.max), MIN: extreme(Math.min) }

export function shiftFormula(raw, rowOffset, colOffset) {
  if (!formulaFor(raw)) return raw
  let tokens
  try {
    tokens = lexer.lex(raw).tokens
  } catch {
    return raw
  }
  let result = ''
  let start = 0
  for (const token of tokens) {
    if (token.tokenType !== lexer.tokenVocabulary.Cell) continue
    const [, fixedCol, label, fixedRow, number] = token.image.match(/^(\$?)([a-z]+)(\$?)(\d+)$/i)
    const col = Address.columnNameToNumber(label.toUpperCase()) + (fixedCol ? 0 : colOffset)
    const row = Number(number) + (fixedRow ? 0 : rowOffset)
    result += raw.slice(start, token.startOffset)
    result +=
      col < 1 || row < 1 || col > FormulaParser.MAX_COLUMN || row > FormulaParser.MAX_ROW
        ? '#REF!'
        : `${fixedCol}${Address.columnNumberToName(col)}${fixedRow}${row}`
    start = token.endOffset + 1
  }
  return result + raw.slice(start)
}

export function referenceSlot(value, start, end) {
  if (!value.startsWith('=')) return null
  if (start === end && /\(\s*\)$/.test(value.slice(0, start))) {
    start--
    end--
  }
  const before = value.slice(0, start)
  const after = value.slice(end)
  if (!/[=(,+\-*/^&<>]\s*$/.test(before) || !/^\s*([),+\-*/^&<>]|$)/.test(after)) return null
  if ((before.match(/"/g)?.length || 0) % 2) return null
  return { before, after: !after && /^=\w+\([^()]*$/.test(before) ? ')' : after }
}

export function calculate(cells, formats) {
  const results = new Map()
  const resolving = new Set()
  const parsers = []

  function verifySheet(sheet) {
    if (sheet && sheet.toLowerCase() !== worksheetName.toLowerCase()) throw FormulaError.REF
  }

  function cellValue({ row, col, sheet }) {
    verifySheet(sheet)
    if (row < 1 || row > rowCount || col < 1 || col > columnCount) return null
    const key = address(row, col)
    if (results.has(key)) return results.get(key)

    const raw = cells.get(key)
    if (!raw) return null
    const formula = formulaFor(raw)
    if (!formula) {
      const value = literal(raw, formats?.get(key)?.type)
      results.set(key, value)
      return value
    }

    if (resolving.has(key) || resolving.size >= 32) throw FormulaError.REF
    const depth = resolving.size
    resolving.add(key)
    try {
      // Each active formula needs its own parser while resolving cell references.
      parsers[depth] ??= new FormulaParser({
        functions,
        onCell: cellValue,
        onRange: rangeValues,
      })
      const result = parsers[depth].parse(formula, {
        row,
        col,
        sheet: worksheetName,
      })
      const type = formats?.get(key)?.type
      const value = type === 'int' && typeof result === 'number' ? Math.trunc(result) : result
      results.set(key, value)
      return value
    } catch (error) {
      const cause = error?.details instanceof FormulaError ? error.details : error
      const value = cause instanceof FormulaError ? cause : FormulaError.VALUE
      results.set(key, value)
      return value
    } finally {
      resolving.delete(key)
    }
  }

  function rangeValues({ from, to, sheet }) {
    verifySheet(sheet)
    const values = []
    for (let row = from.row; row <= Math.min(to.row, rowCount); row++) {
      const valuesInRow = []
      for (let col = from.col; col <= Math.min(to.col, columnCount); col++) {
        valuesInRow.push(cellValue({ row, col, sheet }))
      }
      if (valuesInRow.length) values.push(valuesInRow)
    }
    return values
  }

  for (const key of cells.keys()) {
    const col = key.charCodeAt(0) - 64
    const row = Number(key.slice(1))
    cellValue({ row, col })
  }
  return results
}

export function display(value, type) {
  if (value instanceof FormulaError) return value.error
  if (type === 'float' && typeof value === 'number') return value.toFixed(2)
  if (typeof value === 'boolean') return value ? 'TRUE' : 'FALSE'
  return value ?? ''
}
