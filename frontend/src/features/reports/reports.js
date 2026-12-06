// F10 reports: pure helpers for the dashboard and the report pages.

const MONTH_RE = /^\d{4}-(0[1-9]|1[0-2])$/
const DATE_RE = /^\d{4}-\d{2}-\d{2}$/
export const MAX_PERIOD_DAYS = 366
const DAY_MS = 86400000

const daysBetween = (from, to) =>
  Math.round(
    (Date.parse(`${to}T00:00:00Z`) - Date.parse(`${from}T00:00:00Z`)) / DAY_MS,
  )

// The period in the URL: ?month=yyyy-MM, or ?from=&to= (inclusive dates).
// Nothing (or anything invalid) means the server's current month.
export function readPeriod(searchParams) {
  const month = searchParams.get('month')
  if (month && MONTH_RE.test(month)) return { month }
  const from = searchParams.get('from')
  const to = searchParams.get('to')
  if (DATE_RE.test(from ?? '') && DATE_RE.test(to ?? '') && from <= to)
    return { from, to }
  return {}
}

// Puts a period in the URL (an empty one clears it) and goes back to page 1.
export function writePeriod(searchParams, period) {
  const next = new URLSearchParams(searchParams)
  for (const key of ['month', 'from', 'to', 'page']) next.delete(key)
  if (period.month) next.set('month', period.month)
  else if (period.from && period.to) {
    next.set('from', period.from)
    next.set('to', period.to)
  }
  return next
}

// The period as it goes in a file name; '' for the default month.
export const periodTag = (period) =>
  period.month ?? (period.from ? `${period.from}_${period.to}` : '')

// A range the API refuses (more than 366 days, from and to included).
export const isRangeTooLong = (from, to) =>
  daysBetween(from, to) + 1 > MAX_PERIOD_DAYS

// Loads every page of a paged report (for CSV), `size` rows at a time.
export async function fetchAllPages(fetchPage, params = {}, size = 100) {
  const rows = []
  for (let page = 0; ; page++) {
    const data = await fetchPage({ ...params, page, size })
    const content = data.content ?? []
    rows.push(...content)
    if (page + 1 >= (data.totalPages ?? 0) || content.length === 0) return rows
  }
}

// BR-1 dashboard cards, in reading order, each linking to its list.
export function dashboardCards(d) {
  return [
    { key: 'checkoutsToday', value: d.checkoutsToday, to: '/staff/loans' },
    {
      key: 'returnsToday',
      value: d.returnsToday,
      to: '/staff/loans?status=RETURNED',
    },
    {
      key: 'activeLoans',
      value: d.activeLoans,
      to: '/staff/loans?status=ACTIVE',
    },
    {
      key: 'overdueLoans',
      value: d.overdueLoans,
      to: '/staff/reports/overdue',
      alert: d.overdueLoans > 0,
    },
    {
      key: 'holdsReady',
      value: d.holdsReady,
      to: '/staff/reservations?tab=ready',
    },
    {
      key: 'holdsPending',
      value: d.holdsPending,
      to: '/staff/reservations?tab=queue',
    },
    {
      key: 'unpaidFines',
      value: d.unpaidFines,
      money: true,
      to: '/staff/fines?status=UNPAID',
    },
    {
      key: 'collection',
      value: d.totalBooks,
      copies: d.totalCopies,
      to: '/search',
    },
  ]
}

// Day of the month for the chart's x axis: '2026-11-05' -> '5'.
export const dayOfMonth = (date) => String(Number(date.slice(8, 10)))

// Chart rows: days after `today` have no figures yet, so the lines stop at
// today instead of dropping to zero.
export const chartDays = (days, today) =>
  days.map((d) =>
    d.date > today ? { date: d.date, checkouts: null, returns: null } : d,
  )
