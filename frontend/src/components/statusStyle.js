const STYLES = {
  loan: { ACTIVE: 'success', OVERDUE: 'danger', RETURNED: 'default' },
  copy: {
    AVAILABLE: 'success',
    ON_LOAN: 'warning',
    ON_HOLD: 'info',
    LOST: 'danger',
    DAMAGED: 'danger',
    WITHDRAWN: 'default',
  },
  reservation: {
    PENDING: 'info',
    READY: 'success',
    FULFILLED: 'default',
    CANCELLED: 'default',
    EXPIRED: 'default',
  },
  fine: { UNPAID: 'danger', PAID: 'success', WAIVED: 'default' },
  user: { ACTIVE: 'success', DEACTIVATED: 'default' },
}

export const STATUS_KEYS = Object.fromEntries(
  Object.entries(STYLES).map(([k, v]) => [k, Object.keys(v)]),
)

export function statusStyle(kind, status) {
  return STYLES[kind]?.[status] ?? 'default'
}
