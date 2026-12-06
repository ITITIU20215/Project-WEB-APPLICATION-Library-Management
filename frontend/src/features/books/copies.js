import { normalizeBarcode } from '../../utils/barcode.js'

// Pure helpers for the staff copies section (F04).

export const MAX_BATCH = 50

// F04 BR-3: the only status changes made by hand. ON_LOAN and ON_HOLD are
// set by checkout and holds.
const MANUAL = {
  AVAILABLE: ['DAMAGED', 'WITHDRAWN', 'LOST'],
  DAMAGED: ['AVAILABLE'],
  ON_LOAN: ['LOST'],
}

export const manualStatuses = (status) => MANUAL[status] ?? []

const text = (v) => {
  const s = v == null ? '' : String(v).trim()
  return s === '' ? null : s
}

// Dialog rows → POST /books/{id}/copies body items, one per row, in order,
// so copies[i] in a 400 still points at row i.
export const toCopyBatch = (rows) =>
  (rows ?? []).map((row) => ({
    barcode: normalizeBarcode(row?.barcode ?? ''),
    location: text(row?.location),
  }))

// Index of the first row with a barcode that already appeared above it.
export function firstRepeatedRow(rows) {
  const seen = new Set()
  const batch = toCopyBatch(rows)
  for (let i = 0; i < batch.length; i++) {
    const code = batch[i].barcode
    if (!code) continue
    if (seen.has(code)) return i
    seen.add(code)
  }
  return -1
}

export const rowOfBarcode = (rows, barcode) =>
  toCopyBatch(rows).findIndex((r) => r.barcode === normalizeBarcode(barcode))

// 400 fieldErrors "copies[2].barcode" → antd Form.List field names.
export function copyFieldErrors(fieldErrors) {
  const fields = []
  const rest = []
  for (const fe of fieldErrors ?? []) {
    const m = /^copies\[(\d+)\]\.(\w+)$/.exec(fe.field ?? '')
    if (m)
      fields.push({
        name: ['copies', Number(m[1]), m[2]],
        errors: [fe.message],
      })
    else rest.push(fe)
  }
  return { fields, rest }
}

// AVAILABLE first, then the rest; barcode order inside a status.
const ORDER = [
  'AVAILABLE',
  'ON_HOLD',
  'ON_LOAN',
  'DAMAGED',
  'LOST',
  'WITHDRAWN',
]
export const sortCopies = (copies) =>
  [...(copies ?? [])].sort(
    (a, b) =>
      ORDER.indexOf(a.status) - ORDER.indexOf(b.status) ||
      a.barcode.localeCompare(b.barcode),
  )
