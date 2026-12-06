// F10 BR-7: reports are exported as CSV in the browser, from the JSON.

const BOM = String.fromCharCode(0xfeff) // so Excel reads the file as UTF-8 (Vietnamese marks)
const NEEDS_QUOTES = /[",\r\n]/
// A text cell starting with one of these would run as a formula in a
// spreadsheet; a leading ' keeps it as text.
const FORMULA_START = /^[=+\-@\t\r]/

function cell(value) {
  if (value === null || value === undefined) return ''
  let text = String(value)
  if (typeof value === 'string' && FORMULA_START.test(text)) text = `'${text}`
  return NEEDS_QUOTES.test(text) ? `"${text.replaceAll('"', '""')}"` : text
}

// columns: { header, key } or { header, value: (row) => any }.
export function toCsv(rows, columns) {
  const read = (row, c) => (c.value ? c.value(row) : row[c.key])
  const lines = [
    columns.map((c) => cell(c.header)).join(','),
    ...rows.map((row) => columns.map((c) => cell(read(row, c))).join(',')),
  ]
  return BOM + lines.join('\r\n')
}

export const csvFileName = (report, period) =>
  `${report}${period ? `-${period}` : ''}.csv`

export function downloadCsv(filename, csv) {
  const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv' }))
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.append(link)
  link.click()
  link.remove()
  setTimeout(() => URL.revokeObjectURL(url), 0)
}
