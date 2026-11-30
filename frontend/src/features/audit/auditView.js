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
