import test from 'node:test'
import assert from 'node:assert/strict'
import {
  chartDays,
  dashboardCards,
  dayOfMonth,
  fetchAllPages,
  isRangeTooLong,
  periodTag,
  readPeriod,
  writePeriod,
} from './reports.js'

const params = (s) => new URLSearchParams(s)

test('the period comes from the URL, a month or a date range', () => {
  assert.deepEqual(readPeriod(params('month=2026-11')), { month: '2026-11' })
  assert.deepEqual(readPeriod(params('from=2026-11-01&to=2026-11-15')), {
    from: '2026-11-01',
    to: '2026-11-15',
  })
  // Missing, half or broken values fall back to the server's month.
  assert.deepEqual(readPeriod(params('')), {})
  assert.deepEqual(readPeriod(params('month=2026-13')), {})
  assert.deepEqual(readPeriod(params('from=2026-11-01')), {})
  assert.deepEqual(readPeriod(params('from=2026-11-15&to=2026-11-01')), {})
})

test('writing a period replaces the old one and resets the page', () => {
  const p = params('from=2026-11-01&to=2026-11-15&page=2&limit=20')
  assert.equal(
    writePeriod(p, { month: '2026-10' }).toString(),
    'limit=20&month=2026-10',
  )
  assert.equal(
    writePeriod(params('month=2026-10'), {
      from: '2026-10-01',
      to: '2026-10-07',
    }).toString(),
    'from=2026-10-01&to=2026-10-07',
  )
  assert.equal(writePeriod(params('month=2026-10&page=1'), {}).toString(), '')
})

test('period tag for file names', () => {
  assert.equal(periodTag({ month: '2026-11' }), '2026-11')
  assert.equal(
    periodTag({ from: '2026-11-01', to: '2026-11-15' }),
    '2026-11-01_2026-11-15',
  )
  assert.equal(periodTag({}), '')
})

test('a range of up to 366 days is allowed, both ends counted', () => {
  assert.ok(!isRangeTooLong('2026-01-01', '2026-12-31'))
  assert.ok(!isRangeTooLong('2024-01-01', '2024-12-31')) // 366 days
  assert.ok(isRangeTooLong('2025-01-01', '2026-01-02'))
})

test('fetchAllPages reads until the last page', async () => {
  const rows = Array.from({ length: 5 }, (_, i) => ({ id: i }))
  const seen = []
  const fetchPage = async ({ page, size, month }) => {
    seen.push([page, size, month])
    const content = rows.slice(page * size, page * size + size)
    return { content, totalPages: Math.ceil(rows.length / size) }
  }
  assert.deepEqual(
    await fetchAllPages(fetchPage, { month: '2026-11' }, 2),
    rows,
  )
  assert.deepEqual(seen, [
    [0, 2, '2026-11'],
    [1, 2, '2026-11'],
    [2, 2, '2026-11'],
  ])
  assert.deepEqual(
    await fetchAllPages(async () => ({ content: [], totalPages: 0 })),
    [],
  )
})

test('dashboard cards link to their lists', () => {
  const cards = dashboardCards({
    checkoutsToday: 3,
    returnsToday: 1,
    activeLoans: 12,
    overdueLoans: 2,
    holdsReady: 1,
    holdsPending: 4,
    unpaidFines: 35000,
    totalBooks: 40,
    totalCopies: 96,
  })
  const by = Object.fromEntries(cards.map((c) => [c.key, c]))
  assert.equal(cards.length, 8)
  assert.equal(by.overdueLoans.to, '/staff/reports/overdue')
  assert.ok(by.overdueLoans.alert)
  assert.equal(by.unpaidFines.to, '/staff/fines?status=UNPAID')
  assert.ok(by.unpaidFines.money)
  assert.equal(by.holdsPending.to, '/staff/reservations?tab=queue')
  assert.deepEqual([by.collection.value, by.collection.copies], [40, 96])
  assert.ok(!dashboardCards({ overdueLoans: 0 }).find((c) => c.alert))
})

test('chart x axis shows the day of the month', () => {
  assert.equal(dayOfMonth('2026-11-05'), '5')
  assert.equal(dayOfMonth('2026-11-30'), '30')
})

test('the chart stops at today', () => {
  const days = [
    { date: '2026-12-05', checkouts: 2, returns: 1 },
    { date: '2026-12-06', checkouts: 0, returns: 3 },
    { date: '2026-12-07', checkouts: 0, returns: 0 },
  ]
  assert.deepEqual(chartDays(days, '2026-12-06'), [
    days[0],
    days[1],
    { date: '2026-12-07', checkouts: null, returns: null },
  ])
})
