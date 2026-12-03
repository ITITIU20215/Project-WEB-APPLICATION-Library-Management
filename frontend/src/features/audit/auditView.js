const KIND_BY_KEY = {
  amount: 'money',
  method: 'method',
  role: 'role',
  dueDate: 'date',
}
const USER_STATUSES = ['ACTIVE', 'DEACTIVATED']

// An audit entry's `details` as display rows. `kind` says how to show the
// value: money, method, role, date, userStatus or text.
export function detailRows(details) {
  if (!details || typeof details !== 'object') return []
  return Object.entries(details)
    .filter(([, value]) => value !== null && value !== undefined)
    .map(([key, value]) => ({
      key,
      value,
      kind:
        KIND_BY_KEY[key] ??
        (USER_STATUSES.includes(value) ? 'userStatus' : 'text'),
    }))
}

// F13 action names, in the order the action filter lists them.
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

export const AUDIT_ENTITY_TYPES = [
  'LOAN',
  'FINE',
  'USER',
  'SETTING',
  'COPY',
  'BOOK',
  'RESERVATION',
]

const DATE_RE = /^\d{4}-\d{2}-\d{2}$/
const ID_RE = /^[1-9]\d*$/

// The audit page's filters from the URL. Unknown values are left out, and so
// is a date range whose start is after its end, so a hand-edited URL shows
// the whole log instead of an error.
export function readAuditFilters(searchParams) {
  const out = {}
  const pick = (key, ok) => {
    const v = searchParams.get(key)?.trim()
    if (v && ok(v)) out[key] = v
  }
  pick('action', (v) => AUDIT_ACTIONS.includes(v))
  pick('entityType', (v) => AUDIT_ENTITY_TYPES.includes(v))
  pick('from', (v) => DATE_RE.test(v))
  pick('to', (v) => DATE_RE.test(v))
  for (const key of ['actorId', 'entityId']) {
    pick(key, (v) => ID_RE.test(v))
    if (out[key]) out[key] = Number(out[key])
  }
  if (out.from && out.to && out.from > out.to) {
    delete out.from
    delete out.to
  }
  return out
}

// The id shown in the record column; a setting has its key instead.
export const recordId = (entry) => entry.entityId ?? entry.details?.key ?? ''
