import { libraryDay, nowIso } from '../clock.js'
import { MockError } from '../errors.js'
import { paginate } from '../paging.js'

export const nextIdIn = (list) =>
  list.reduce((max, item) => Math.max(max, item.id ?? 0), 0) + 1

// F13 action names.
export const AUDIT_ACTIONS = [
  'LOAN_CHECKOUT',
  'LOAN_RETURN',
  'LOAN_RENEW',
  'FINE_PAYMENT',
  'FINE_WAIVED',
  'USER_CREATED',
  'USER_ROLE_CHANGED',
  'USER_STATUS_CHANGED',
  'SETTING_CHANGED',
  'COPY_STATUS_CHANGED',
  'BOOK_DELETED',
  'HOLD_EXPIRED',
]

// Append-only audit trail (F10 reads db.auditLogs).
export function audit(
  db,
  { actorId = null, action, entityType, entityId = null, details = null },
) {
  const entry = {
    id: nextIdIn(db.auditLogs),
    actorId,
    action,
    entityType,
    entityId,
    details,
    createdAt: nowIso(),
  }
  db.auditLogs.push(entry)
  return entry
}

const DATE_RE = /^\d{4}-\d{2}-\d{2}$/

function dateParam(searchParams, field) {
  const value = searchParams.get(field)
  if (!value) return null
  if (!DATE_RE.test(value)) {
    throw new MockError(400, 'Validation failed', {
      fieldErrors: [{ field, message: 'must be a date (yyyy-MM-dd)' }],
    })
  }
  return value
}

export function toAuditLogResponse(db, entry) {
  const actor = db.users.find((u) => u.id === entry.actorId)
  return {
    id: entry.id,
    action: entry.action,
    entityType: entry.entityType,
    entityId: entry.entityId,
    details: entry.details,
    createdAt: entry.createdAt,
    actor: actor ? { id: actor.id, fullName: actor.fullName } : null,
  }
}

// GET /audit-logs?actorId=&action=&entityType=&entityId=&from=&to= (newest
// first). from and to are library days, both inclusive.
export function listAuditLogs(db, searchParams) {
  const from = dateParam(searchParams, 'from')
  const to = dateParam(searchParams, 'to')
  if (from && to && from > to) {
    throw new MockError(400, 'from must not be after to', {
      code: 'INVALID_DATE_RANGE',
    })
  }
  const actorId = searchParams.get('actorId')
  const action = searchParams.get('action')
  const entityType = searchParams.get('entityType')
  const entityId = searchParams.get('entityId')
  const rows = db.auditLogs
    .filter((e) => {
      const day = libraryDay(e.createdAt)
      return (
        (!actorId || e.actorId === Number(actorId)) &&
        (!action || e.action === action) &&
        (!entityType || e.entityType === entityType) &&
        (!entityId || String(e.entityId) === entityId) &&
        (!from || day >= from) &&
        (!to || day <= to)
      )
    })
    .sort((a, b) => b.createdAt.localeCompare(a.createdAt) || b.id - a.id)
    .map((e) => toAuditLogResponse(db, e))
  const params = new URLSearchParams(searchParams)
  params.delete('sort')
  return paginate(rows, params)
}
