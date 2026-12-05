import { nowIso, today } from '../clock.js'
import { MockError } from '../errors.js'
import { audit, nextIdIn } from './audit.js'
import { normalizeBarcode, requireBook, toCopyResponse } from './catalog.js'

// F04 writes: add a batch, edit, manual status changes, delete.

const STATUSES = [
  'AVAILABLE',
  'ON_LOAN',
  'ON_HOLD',
  'LOST',
  'DAMAGED',
  'WITHDRAWN',
]
const BARCODE_RE = /^[A-Z0-9-]{3,50}$/
const DATE_RE = /^\d{4}-\d{2}-\d{2}$/
const MAX_BATCH = 50

// BR-3: the only manual changes. ON_LOAN and ON_HOLD belong to F06/F07.
const ALLOWED = {
  AVAILABLE: ['DAMAGED', 'WITHDRAWN', 'LOST'],
  DAMAGED: ['AVAILABLE'],
  ON_LOAN: ['LOST'],
}

const invalid = (fieldErrors) =>
  new MockError(400, 'Validation failed', { code: 'validation', fieldErrors })

export function requireCopy(db, id) {
  const copy = db.copies.find((c) => c.id === Number(id))
  if (!copy) {
    throw new MockError(404, 'Copy not found', {
      code: 'COPY_NOT_FOUND',
      params: { id },
    })
  }
  return copy
}

function locationError(location, field) {
  return location != null && String(location).length > 50
    ? { field, message: 'size must be at most 50' }
    : null
}

function dateError(value, field) {
  return value != null && value !== '' && !DATE_RE.test(String(value))
    ? { field, message: 'must be a date (yyyy-MM-dd)' }
    : null
}

// POST /books/{bookId}/copies { copies: [{ barcode, location?, acquiredAt? }] }
// → 201 [CopyResponse]. The whole batch is accepted or rejected.
export function addCopies(db, bookId, body = {}) {
  const book = requireBook(db, bookId)
  const items = body.copies
  if (!Array.isArray(items) || items.length === 0 || items.length > MAX_BATCH) {
    throw invalid([
      { field: 'copies', message: `must have 1 to ${MAX_BATCH} items` },
    ])
  }
  const errors = []
  const rows = items.map((item, i) => {
    const barcode = normalizeBarcode(item?.barcode)
    if (!BARCODE_RE.test(barcode))
      errors.push({
        field: `copies[${i}].barcode`,
        message: '3-50 characters: letters, digits or -',
      })
    const loc =
      item?.location == null || String(item.location).trim() === ''
        ? null
        : String(item.location).trim()
    const err =
      locationError(loc, `copies[${i}].location`) ??
      dateError(item?.acquiredAt, `copies[${i}].acquiredAt`)
    if (err) errors.push(err)
    return { barcode, location: loc, acquiredAt: item?.acquiredAt || today() }
  })
  if (errors.length) throw invalid(errors)

  const seen = new Set()
  for (const { barcode } of rows) {
    if (seen.has(barcode)) {
      throw new MockError(
        400,
        `Barcode ${barcode} appears twice in the request`,
        {
          code: 'DUPLICATE_BARCODE',
          params: { barcode },
        },
      )
    }
    seen.add(barcode)
  }
  const taken = rows.find((r) => db.copies.some((c) => c.barcode === r.barcode))
  if (taken) {
    throw new MockError(409, `Barcode ${taken.barcode} already exists`, {
      code: 'BARCODE_EXISTS',
      params: { barcode: taken.barcode },
    })
  }

  const now = nowIso()
  return rows.map((row) => {
    const copy = {
      id: nextIdIn(db.copies),
      bookId: book.id,
      ...row,
      status: 'AVAILABLE',
      createdAt: now,
      updatedAt: now,
    }
    db.copies.push(copy)
    return toCopyResponse(db, copy)
  })
}

// PUT /copies/{id} { location?, acquiredAt? }: status is not changed here.
export function updateCopy(db, id, body = {}) {
  const copy = requireCopy(db, id)
  const location =
    body.location == null || String(body.location).trim() === ''
      ? null
      : String(body.location).trim()
  const err =
    locationError(location, 'location') ??
    dateError(body.acquiredAt, 'acquiredAt')
  if (err) throw invalid([err])
  copy.location = location
  if (body.acquiredAt) copy.acquiredAt = body.acquiredAt
  copy.updatedAt = nowIso()
  return toCopyResponse(db, copy)
}

// PATCH /copies/{id}/status { status }, F04 BR-3, audited.
export function changeCopyStatus(db, id, status, actor) {
  const copy = requireCopy(db, id)
  if (!STATUSES.includes(status)) {
    throw invalid([
      { field: 'status', message: `must be one of ${STATUSES.join(', ')}` },
    ])
  }
  if (copy.status === status) return toCopyResponse(db, copy)
  if (!(ALLOWED[copy.status] ?? []).includes(status)) {
    throw new MockError(
      409,
      `A copy cannot go from ${copy.status} to ${status} by hand`,
      {
        code: 'COPY_STATUS_NOT_ALLOWED',
        params: { from: copy.status, to: status },
      },
    )
  }
  const from = copy.status
  copy.status = status
  copy.updatedAt = nowIso()
  audit(db, {
    actorId: actor?.id ?? null,
    action: 'COPY_STATUS_CHANGED',
    entityType: 'COPY',
    entityId: copy.id,
    details: { barcode: copy.barcode, from, to: status },
  })
  return toCopyResponse(db, copy)
}

// DELETE /copies/{id}: only a copy that was never lent (BR-6).
export function deleteCopy(db, id) {
  const copy = requireCopy(db, id)
  if (db.loans.some((l) => l.copyId === copy.id)) {
    throw new MockError(409, 'This copy has loans and cannot be deleted', {
      code: 'COPY_HAS_LOANS',
      params: { barcode: copy.barcode },
    })
  }
  db.copies = db.copies.filter((c) => c.id !== copy.id)
}
