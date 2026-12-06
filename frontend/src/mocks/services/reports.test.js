import test from 'node:test'
import assert from 'node:assert/strict'
import { MOCK_TODAY, addDays } from '../clock.js'
import { createSeed } from '../seed.js'
import { getSetting } from './settings.js'
import {
  activeMembers,
  circulation,
  dashboard,
  overdue,
  readPeriod,
  topBooks,
} from './reports.js'

const params = (qs = '') => new URLSearchParams(qs)
const members = (db) => db.users.filter((u) => u.role === 'MEMBER')

// A seed with no loans, holds or fines, so each test adds exactly what it
// counts.
function emptyDb() {
  const db = createSeed()
  db.loans = []
  db.reservations = []
  db.fines = []
  db.payments = []
  return db
}

let nextLoanId = 1
function addLoan(db, { copy, member, checkout, due, returned, renewCount }) {
  const loan = {
    id: nextLoanId++,
    copyId: copy.id,
    memberId: member.id,
    // 03:00Z is 10:00 in the library: the same library day.
    checkoutAt: `${checkout}T03:00:00.000Z`,
    dueDate: due ?? addDays(checkout, 14),
    returnedAt: returned ? `${returned}T03:00:00.000Z` : null,
    renewCount: renewCount ?? 0,
    status: returned ? 'RETURNED' : 'ACTIVE',
  }
  db.loans.push(loan)
  return loan
}

test('dashboard counts today in the library time zone (criterion 1)', () => {
  const db = emptyDb()
  const [a, b, c, d] = members(db)
  const copies = db.copies
  for (const [i, m] of [a, b, c].entries()) {
    addLoan(db, { copy: copies[i], member: m, checkout: MOCK_TODAY })
  }
  addLoan(db, {
    copy: copies[3],
    member: d,
    checkout: addDays(MOCK_TODAY, -5),
    returned: MOCK_TODAY,
  })
  // 18:00Z the day before is 01:00 today in Ho Chi Minh City: counted.
  addLoan(db, { copy: copies[4], member: d, checkout: MOCK_TODAY }).checkoutAt =
    `${addDays(MOCK_TODAY, -1)}T18:00:00.000Z`
  // 17:30Z today is already tomorrow there: not counted.
  addLoan(db, { copy: copies[5], member: d, checkout: MOCK_TODAY }).checkoutAt =
    `${MOCK_TODAY}T17:30:00.000Z`

  const res = dashboard(db)
  assert.equal(res.date, MOCK_TODAY)
  assert.equal(res.checkoutsToday, 4)
  assert.equal(res.returnsToday, 1)
  assert.equal(res.activeLoans, 5)
  assert.equal(res.totalBooks, db.books.length)
  assert.equal(res.totalCopies, db.copies.length)
})

test('dashboard: overdue loans, holds and unpaid fines net of payments', () => {
  const db = emptyDb()
  const [a, b] = members(db)
  addLoan(db, {
    copy: db.copies[0],
    member: a,
    checkout: '2026-11-01',
    due: addDays(MOCK_TODAY, -1),
  })
  addLoan(db, {
    copy: db.copies[1],
    member: b,
    checkout: '2026-11-20',
    due: MOCK_TODAY, // due today is not overdue yet
  })
  db.reservations.push(
    { id: 1, status: 'READY' },
    { id: 2, status: 'PENDING' },
    { id: 3, status: 'PENDING' },
    { id: 4, status: 'CANCELLED' },
  )
  db.fines.push(
    { id: 1, amount: 20000, status: 'UNPAID' },
    { id: 2, amount: 15000, status: 'PAID' },
    { id: 3, amount: 9000, status: 'WAIVED' },
  )
  db.payments.push({ id: 1, fineId: 1, amount: 5000 })
  const res = dashboard(db)
  assert.equal(res.overdueLoans, 1)
  assert.equal(res.holdsReady, 1)
  assert.equal(res.holdsPending, 2)
  assert.equal(res.unpaidFines, 15000)
})

test('circulation has one row per day and totals match the loans (criterion 2)', () => {
  const db = emptyDb()
  const [a, b] = members(db)
  addLoan(db, {
    copy: db.copies[0],
    member: a,
    checkout: '2026-11-03',
    returned: '2026-11-10',
    renewCount: 1,
  })
  addLoan(db, { copy: db.copies[1], member: a, checkout: '2026-11-03' })
  addLoan(db, { copy: db.copies[2], member: b, checkout: '2026-11-30' })
  // Checked out in October, returned in November: a November return only.
  addLoan(db, {
    copy: db.copies[3],
    member: b,
    checkout: '2026-10-25',
    returned: '2026-11-02',
    renewCount: 2,
  })
  db.fines.push(
    {
      id: 1,
      amount: 20000,
      status: 'UNPAID',
      createdAt: '2026-11-07T03:00:00.000Z',
    },
    {
      id: 2,
      amount: 5000,
      status: 'PAID',
      createdAt: '2026-10-31T03:00:00.000Z',
    },
  )
  db.payments.push({
    id: 1,
    fineId: 2,
    amount: 5000,
    createdAt: '2026-11-01T03:00:00.000Z',
  })
  const res = circulation(db, params('month=2026-11'))
  assert.equal(res.month, '2026-11')
  assert.equal(res.days.length, 30)
  assert.equal(res.days[0].date, '2026-11-01')
  assert.equal(res.days.at(-1).date, '2026-11-30')
  assert.deepEqual(res.days[2], {
    date: '2026-11-03',
    checkouts: 2,
    returns: 0,
  })
  assert.deepEqual(res.days[1], {
    date: '2026-11-02',
    checkouts: 0,
    returns: 1,
  })
  assert.deepEqual(res.totals, {
    checkouts: 3,
    returns: 2,
    renewals: 1,
    borrowers: 2,
    finesCreated: 20000,
    finesCollected: 5000,
  })
})

test('circulation: the seed history adds up, a future month is zeros', () => {
  const db = createSeed()
  const res = circulation(db, params('month=2026-11'))
  const sum = (key) => res.days.reduce((s, d) => s + d[key], 0)
  assert.equal(sum('checkouts'), res.totals.checkouts)
  assert.equal(sum('returns'), res.totals.returns)
  assert.ok(res.totals.checkouts > 50)

  const future = circulation(db, params('month=2027-02'))
  assert.equal(future.days.length, 28)
  assert.ok(future.days.every((d) => d.checkouts === 0 && d.returns === 0))
  assert.equal(future.totals.checkouts, 0)

  assert.equal(circulation(db, params()).month, MOCK_TODAY.slice(0, 7))
  assert.equal(circulation(db, params('month=2028-02')).days.length, 29)
})

test('a bad month is 400 (criterion 6)', () => {
  const db = createSeed()
  for (const month of ['2026-13', '2026-1', 'nov']) {
    assert.throws(
      () => circulation(db, params(`month=${month}`)),
      (e) =>
        e.status === 400 &&
        e.code === 'validation' &&
        e.fieldErrors[0].field === 'month',
    )
  }
})

test('overdue: most days first, with the estimated fine (criterion 3)', () => {
  const db = emptyDb()
  const [a, b] = members(db)
  const two = addLoan(db, {
    copy: db.copies[0],
    member: a,
    checkout: '2026-11-01',
    due: addDays(MOCK_TODAY, -2),
  })
  const five = addLoan(db, {
    copy: db.copies[1],
    member: b,
    checkout: '2026-11-01',
    due: addDays(MOCK_TODAY, -5),
  })
  addLoan(db, {
    copy: db.copies[2],
    member: b,
    checkout: '2026-11-01',
    due: addDays(MOCK_TODAY, -9),
    returned: '2026-11-25',
  })
  const perDay = getSetting(db, 'fine.per.day')
  const page = overdue(db, params())
  assert.equal(page.totalElements, 2)
  assert.deepEqual(
    page.content.map((r) => r.loanId),
    [five.id, two.id],
  )
  const [first] = page.content
  assert.equal(first.daysOverdue, 5)
  assert.equal(first.estimatedFine, 5 * perDay)
  assert.equal(first.member.email, b.email)
  assert.ok('phone' in first.member)
  assert.equal(first.barcode, db.copies[1].barcode)
  assert.equal(first.dueDate, five.dueDate)
})

test('overdue pages like any list and ignores sort', () => {
  const db = createSeed()
  const all = overdue(db, params('size=100'))
  assert.ok(all.totalElements >= 2)
  const days = all.content.map((r) => r.daysOverdue)
  assert.deepEqual(
    days,
    [...days].sort((x, y) => y - x),
  )
  const first = overdue(db, params('size=1&page=0&sort=dueDate,asc'))
  assert.equal(first.content.length, 1)
  assert.equal(first.content[0].loanId, all.content[0].loanId)
})

test('top books ranks by loans in the period, ties by title (criterion 4)', () => {
  const db = emptyDb()
  const [m] = members(db)
  const copiesOf = (book) => db.copies.filter((c) => c.bookId === book.id)
  const [bookA, bookB, bookC] = [...db.books]
    .filter((b) => copiesOf(b).length > 0)
    .slice(0, 3)
  const lend = (book, times, day) => {
    for (let i = 0; i < times; i++) {
      addLoan(db, { copy: copiesOf(book)[0], member: m, checkout: day })
    }
  }
  lend(bookA, 4, '2026-11-05')
  lend(bookB, 2, '2026-11-06')
  lend(bookC, 2, '2026-11-07')
  lend(bookB, 5, '2026-10-30') // outside the month
  const res = topBooks(db, params('month=2026-11'))
  assert.deepEqual(res[0], {
    rank: 1,
    book: { id: bookA.id, title: bookA.title },
    loanCount: 4,
  })
  const tied = [bookB, bookC].sort((x, y) => x.title.localeCompare(y.title))
  assert.deepEqual(
    res.slice(1).map((r) => [r.rank, r.book.id, r.loanCount]),
    [
      [2, tied[0].id, 2],
      [3, tied[1].id, 2],
    ],
  )
  assert.equal(topBooks(db, params('month=2026-11&limit=1')).length, 1)
  const range = topBooks(db, params('from=2026-10-01&to=2026-11-30'))
  assert.equal(range[0].book.id, bookB.id)
  assert.equal(range[0].loanCount, 7)
})

test('top books: limit is 1..50, default 10', () => {
  const db = createSeed()
  assert.ok(topBooks(db, params('month=2026-11')).length <= 10)
  assert.throws(
    () => topBooks(db, params('limit=51')),
    (e) => e.status === 400 && e.fieldErrors[0].field === 'limit',
  )
  assert.throws(
    () => topBooks(db, params('limit=0')),
    (e) => e.status === 400 && e.code === 'validation',
  )
  assert.throws(
    () => topBooks(db, params('limit=ten')),
    (e) =>
      e.status === 400 &&
      e.code === 'INVALID_PARAM' &&
      e.params.name === 'limit',
  )
})

test('active members: count and a paged list, most loans first', () => {
  const db = emptyDb()
  const [a, b, c] = members(db)
  addLoan(db, { copy: db.copies[0], member: a, checkout: '2026-11-02' })
  addLoan(db, { copy: db.copies[1], member: b, checkout: '2026-11-03' })
  addLoan(db, { copy: db.copies[2], member: b, checkout: '2026-11-04' })
  addLoan(db, { copy: db.copies[3], member: c, checkout: '2026-10-04' })
  const res = activeMembers(db, params('month=2026-11&size=1'))
  assert.equal(res.count, 2)
  assert.equal(res.members.totalElements, 2)
  assert.equal(res.members.content.length, 1)
  assert.deepEqual(res.members.content[0], {
    member: { id: b.id, fullName: b.fullName, email: b.email },
    loanCount: 2,
  })
})

test('period: month or from+to, never both, at most 366 days', () => {
  assert.deepEqual(readPeriod(params('month=2026-02')), {
    from: '2026-02-01',
    to: '2026-02-28',
  })
  assert.deepEqual(readPeriod(params()), {
    from: `${MOCK_TODAY.slice(0, 7)}-01`,
    to: `${MOCK_TODAY.slice(0, 7)}-30`,
  })
  assert.deepEqual(readPeriod(params('from=2026-01-01&to=2026-12-31')), {
    from: '2026-01-01',
    to: '2026-12-31',
  })
  const code = (qs) => {
    try {
      readPeriod(params(qs))
    } catch (e) {
      return [e.status, e.code]
    }
    return null
  }
  assert.deepEqual(code('month=2026-11&from=2026-11-01&to=2026-11-02'), [
    400,
    'INVALID_PERIOD',
  ])
  assert.deepEqual(code('from=2026-11-01'), [400, 'INVALID_PERIOD'])
  assert.deepEqual(code('from=2026-11-05&to=2026-11-01'), [
    400,
    'INVALID_DATE_RANGE',
  ])
  assert.deepEqual(code('from=2026-11-31&to=2026-12-01'), [400, 'validation'])
  // 2024 is a leap year: 366 days is fine, 367 is not.
  assert.equal(code('from=2024-01-01&to=2024-12-31'), null)
  assert.deepEqual(code('from=2024-01-01&to=2025-01-01'), [
    400,
    'PERIOD_TOO_LONG',
  ])
})
