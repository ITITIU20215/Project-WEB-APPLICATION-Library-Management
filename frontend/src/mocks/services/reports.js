import { addDays, daysBetween, libraryDay, today } from '../clock.js'
import { MockError } from '../errors.js'
import { paginate } from '../paging.js'
import { paidAmount } from './fines.js'
import { getSetting } from './settings.js'

// F10: read-only aggregates over loans, holds and fines. Days are library
// days (Asia/Ho_Chi_Minh), not UTC days.

const MONTH_RE = /^(\d{4})-(0[1-9]|1[0-2])$/
const DATE_RE = /^\d{4}-\d{2}-\d{2}$/
const MAX_PERIOD_DAYS = 366
const DEFAULT_LIMIT = 10
const MAX_LIMIT = 50

const invalid = (field, message) =>
  new MockError(400, 'Validation failed', {
    code: 'validation',
    fieldErrors: [{ field, message }],
  })

const isRealDate = (value) =>
  DATE_RE.test(value) &&
  new Date(`${value}T00:00:00Z`).toISOString().slice(0, 10) === value

function monthRange(month) {
  const m = MONTH_RE.exec(month)
  if (!m) throw invalid('month', 'must be a month (yyyy-MM)')
  const [year, mon] = [Number(m[1]), Number(m[2])]
  const last = new Date(Date.UTC(year, mon, 0)).getUTCDate()
  return {
    from: `${month}-01`,
    to: `${month}-${String(last).padStart(2, '0')}`,
  }
}

const currentMonth = () => today().slice(0, 7)

// Period: `month`, or `from` + `to` (inclusive, at most 366 days), never
// both. Nothing given means the current month.
export function readPeriod(searchParams) {
  const month = searchParams.get('month') || null
  const from = searchParams.get('from') || null
  const to = searchParams.get('to') || null
  if (month && (from || to)) {
    throw new MockError(400, 'Give either month or from and to, not both', {
      code: 'INVALID_PERIOD',
    })
  }
  if (month) return monthRange(month)
  if (!from && !to) return monthRange(currentMonth())
  if (!from || !to) {
    throw new MockError(400, 'from and to must be given together', {
      code: 'INVALID_PERIOD',
    })
  }
  for (const [field, value] of [
    ['from', from],
    ['to', to],
  ]) {
    if (!isRealDate(value)) throw invalid(field, 'must be a date (yyyy-MM-dd)')
  }
  if (from > to) {
    throw new MockError(400, 'from must not be after to', {
      code: 'INVALID_DATE_RANGE',
    })
  }
  if (daysBetween(from, to) + 1 > MAX_PERIOD_DAYS) {
    throw new MockError(
      400,
      `The period is longer than ${MAX_PERIOD_DAYS} days`,
      {
        code: 'PERIOD_TOO_LONG',
        params: { maxDays: MAX_PERIOD_DAYS },
      },
    )
  }
  return { from, to }
}

const inPeriod = (iso, { from, to }) => {
  if (!iso) return false
  const day = libraryDay(iso)
  return day >= from && day <= to
}

const isOverdue = (loan, day) => loan.status === 'ACTIVE' && loan.dueDate < day

const unpaidTotal = (db) =>
  db.fines
    .filter((f) => f.status === 'UNPAID')
    .reduce((sum, f) => sum + f.amount - paidAmount(db, f), 0)

// GET /reports/dashboard (Librarian, Admin), BR-1.
export function dashboard(db) {
  const day = today()
  const on = (iso) => iso != null && libraryDay(iso) === day
  const holds = (status) =>
    db.reservations.filter((r) => r.status === status).length
  return {
    date: day,
    checkoutsToday: db.loans.filter((l) => on(l.checkoutAt)).length,
    returnsToday: db.loans.filter((l) => on(l.returnedAt)).length,
    activeLoans: db.loans.filter((l) => l.status === 'ACTIVE').length,
    overdueLoans: db.loans.filter((l) => isOverdue(l, day)).length,
    holdsReady: holds('READY'),
    holdsPending: holds('PENDING'),
    unpaidFines: unpaidTotal(db),
    totalBooks: db.books.length,
    totalCopies: db.copies.length,
  }
}

// GET /reports/circulation?month=yyyy-MM (Admin), BR-2. One row per day of
// the month, zeros included; a future month is all zeros.
export function circulation(db, searchParams) {
  const month = searchParams.get('month') || currentMonth()
  const period = monthRange(month)
  const days = []
  for (let d = period.from; d <= period.to; d = addDays(d, 1)) {
    days.push({ date: d, checkouts: 0, returns: 0 })
  }
  const row = (iso) => days.find((r) => r.date === libraryDay(iso))
  const checkedOut = db.loans.filter((l) => inPeriod(l.checkoutAt, period))
  checkedOut.forEach((l) => row(l.checkoutAt).checkouts++)
  db.loans
    .filter((l) => inPeriod(l.returnedAt, period))
    .forEach((l) => row(l.returnedAt).returns++)
  return {
    month,
    days,
    totals: {
      checkouts: checkedOut.length,
      returns: days.reduce((sum, r) => sum + r.returns, 0),
      // Approximation (BR-2): renewals of loans checked out in the month.
      renewals: checkedOut.reduce((sum, l) => sum + l.renewCount, 0),
      borrowers: new Set(checkedOut.map((l) => l.memberId)).size,
      finesCreated: db.fines
        .filter((f) => inPeriod(f.createdAt, period))
        .reduce((sum, f) => sum + f.amount, 0),
      finesCollected: db.payments
        .filter((p) => inPeriod(p.createdAt, period))
        .reduce((sum, p) => sum + p.amount, 0),
    },
  }
}

// GET /reports/overdue?page=&size= (Librarian, Admin), BR-3. Most days
// overdue first; the fine is an estimate (days × fine.per.day).
export function overdue(db, searchParams) {
  const day = today()
  const perDay = getSetting(db, 'fine.per.day')
  const rows = db.loans
    .filter((l) => isOverdue(l, day))
    .map((loan) => {
      const copy = db.copies.find((c) => c.id === loan.copyId)
      const book = db.books.find((b) => b.id === copy.bookId)
      const member = db.users.find((u) => u.id === loan.memberId)
      const daysOverdue = daysBetween(loan.dueDate, day)
      return {
        loanId: loan.id,
        member: {
          id: member.id,
          fullName: member.fullName,
          email: member.email,
          phone: member.phone ?? null,
        },
        book: { id: book.id, title: book.title },
        barcode: copy.barcode,
        dueDate: loan.dueDate,
        daysOverdue,
        estimatedFine: daysOverdue * perDay,
      }
    })
    .sort((a, b) => b.daysOverdue - a.daysOverdue || a.loanId - b.loanId)
  return pageOf(rows, searchParams)
}

function readLimit(searchParams) {
  const raw = searchParams.get('limit')
  if (raw == null || raw === '') return DEFAULT_LIMIT
  const n = Number(raw)
  if (!Number.isInteger(n)) {
    throw new MockError(400, 'Invalid limit', {
      code: 'INVALID_PARAM',
      params: { name: 'limit' },
    })
  }
  if (n < 1 || n > MAX_LIMIT) {
    throw invalid('limit', `must be between 1 and ${MAX_LIMIT}`)
  }
  return n
}

const loansIn = (db, period) =>
  db.loans.filter((l) => inPeriod(l.checkoutAt, period))

// GET /reports/top-books?month= | from=&to= &limit=10 (Admin), BR-4. Ties
// are broken by title.
export function topBooks(db, searchParams) {
  const period = readPeriod(searchParams)
  const limit = readLimit(searchParams)
  const counts = new Map()
  for (const loan of loansIn(db, period)) {
    const bookId = db.copies.find((c) => c.id === loan.copyId).bookId
    counts.set(bookId, (counts.get(bookId) ?? 0) + 1)
  }
  return [...counts]
    .map(([bookId, loanCount]) => ({
      book: db.books.find((b) => b.id === bookId),
      loanCount,
    }))
    .sort(
      (a, b) =>
        b.loanCount - a.loanCount || a.book.title.localeCompare(b.book.title),
    )
    .slice(0, limit)
    .map(({ book, loanCount }, i) => ({
      rank: i + 1,
      book: { id: book.id, title: book.title },
      loanCount,
    }))
}

// GET /reports/active-members?month= | from=&to= &page=&size= (Admin), BR-5.
// Members with at least one checkout in the period, most loans first.
export function activeMembers(db, searchParams) {
  const period = readPeriod(searchParams)
  const counts = new Map()
  for (const loan of loansIn(db, period)) {
    counts.set(loan.memberId, (counts.get(loan.memberId) ?? 0) + 1)
  }
  const rows = [...counts]
    .map(([memberId, loanCount]) => {
      const m = db.users.find((u) => u.id === memberId)
      return {
        member: { id: m.id, fullName: m.fullName, email: m.email },
        loanCount,
      }
    })
    .sort(
      (a, b) =>
        b.loanCount - a.loanCount ||
        a.member.fullName.localeCompare(b.member.fullName),
    )
  return { count: rows.length, members: pageOf(rows, searchParams) }
}

// The rows are already in report order: ignore any `sort` parameter.
function pageOf(rows, searchParams) {
  const params = new URLSearchParams(searchParams)
  params.delete('sort')
  return paginate(rows, params)
}
