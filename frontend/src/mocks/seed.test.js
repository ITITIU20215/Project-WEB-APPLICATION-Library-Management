import test from 'node:test'
import assert from 'node:assert/strict'
import { createSeed } from './seed.js'

const seed = createSeed()
const user = (email) => seed.users.find((u) => u.email === email)
const book = (title) => seed.books.find((b) => b.title === title)
const copy = (barcode) => seed.copies.find((c) => c.barcode === barcode)
const active = seed.loans.filter((l) => l.status === 'ACTIVE')

test('every ACTIVE loan has an ON_LOAN copy and no copy is lent twice', () => {
  const seen = new Set()
  for (const loan of active) {
    const c = seed.copies.find((x) => x.id === loan.copyId)
    assert.equal(c.status, 'ON_LOAN', c.barcode)
    assert.ok(!seen.has(loan.copyId), `copy ${loan.copyId} lent twice`)
    seen.add(loan.copyId)
  }
})

test('catalog has about 60 titles in 5 categories and about 150 copies', () => {
  assert.equal(seed.categories.length, 5)
  assert.ok(seed.books.length >= 55 && seed.books.length <= 65)
  assert.ok(seed.copies.length >= 130 && seed.copies.length <= 170)
  assert.equal(
    new Set(seed.copies.map((c) => c.barcode)).size,
    seed.copies.length,
  )
})

test('Vật lý đại cương A1 has IU-002931 available at B2-14', () => {
  const c = copy('IU-002931')
  assert.equal(c.status, 'AVAILABLE')
  assert.equal(c.location, 'B2-14')
  assert.equal(c.bookId, book('Giáo trình Vật lý đại cương A1').id)
})

test('all 4 copies of Introduction to Algorithms are ON_LOAN', () => {
  const b = book('Introduction to Algorithms (4th ed.)')
  const copies = seed.copies.filter((c) => c.bookId === b.id)
  assert.equal(copies.length, 4)
  assert.ok(copies.every((c) => c.status === 'ON_LOAN'))
  const loan = active.find((l) => l.copyId === copy('IU-000402').id)
  assert.equal(loan.dueDate, '2026-12-01')
  assert.notEqual(loan.memberId, user('member@demo.local').id)
})

test('member holds position 1 on Introduction to Algorithms', () => {
  const b = book('Introduction to Algorithms (4th ed.)')
  const pending = seed.reservations
    .filter((r) => r.bookId === b.id && r.status === 'PENDING')
    .sort((x, y) => x.createdAt.localeCompare(y.createdAt))
  assert.equal(pending[0].memberId, user('member@demo.local').id)
})

test('Clean Code has the member loan and another member on hold', () => {
  const b = book('Clean Code')
  const loan = active.find((l) => l.copyId === copy('IU-004512').id)
  assert.equal(loan.memberId, user('member@demo.local').id)
  assert.equal(loan.dueDate, '2026-11-29')
  assert.equal(loan.renewCount, 0)
  const hold = seed.reservations.find(
    (r) => r.bookId === b.id && r.status === 'PENDING',
  )
  assert.notEqual(hold.memberId, user('member@demo.local').id)
})

test('member has exactly 3 ACTIVE loans with the fixture due dates', () => {
  const mine = active.filter((l) => l.memberId === user('member@demo.local').id)
  assert.deepEqual(mine.map((l) => l.dueDate).sort(), [
    '2026-11-22',
    '2026-11-29',
    '2026-12-06',
  ])
  const byBarcode = (code) => mine.find((l) => l.copyId === copy(code).id)
  assert.equal(byBarcode('IU-003388').renewCount, 2)
  assert.equal(byBarcode('IU-001207').renewCount, 1)
})

test('fines: member 20 000 UNPAID, blocked 60 000 UNPAID', () => {
  const sum = (email) =>
    seed.fines
      .filter((f) => f.memberId === user(email).id && f.status === 'UNPAID')
      .reduce((s, f) => s + f.amount, 0)
  assert.equal(sum('member@demo.local'), 20000)
  assert.equal(sum('blocked@demo.local'), 60000)
})

test('member has one PAID fine with a full CASH payment', () => {
  const member = user('member@demo.local')
  const paid = seed.fines.filter(
    (f) => f.memberId === member.id && f.status === 'PAID',
  )
  assert.equal(paid.length, 1)
  const payments = seed.payments.filter((p) => p.fineId === paid[0].id)
  assert.equal(payments.length, 1)
  assert.equal(payments[0].amount, paid[0].amount)
  assert.equal(payments[0].method, 'CASH')
})

test('member has 2 unread notifications: OVERDUE (IU-003388) and DUE_SOON', () => {
  const member = user('member@demo.local')
  const mine = seed.notifications.filter((n) => n.userId === member.id)
  const unread = mine.filter((n) => !n.read)
  assert.deepEqual(unread.map((n) => n.type).sort(), ['DUE_SOON', 'OVERDUE'])
  const overdue = unread.find((n) => n.type === 'OVERDUE')
  const loan = seed.loans.find((l) => l.id === overdue.loanId)
  assert.equal(loan.copyId, copy('IU-003388').id)
  assert.equal(overdue.params.bookTitle.length > 0, true)
  assert.equal(mine.length - unread.length, 1)
})

test('history spreads returned loans across 2026-11-01..2026-11-28', () => {
  const perDay = {}
  for (const l of seed.loans) {
    if (l.status !== 'RETURNED') continue
    const day = l.checkoutAt.slice(0, 10)
    perDay[day] = (perDay[day] ?? 0) + 1
  }
  for (let d = 1; d <= 28; d++) {
    const day = `2026-11-${String(d).padStart(2, '0')}`
    assert.ok((perDay[day] ?? 0) >= 3, `${day} has too few checkouts`)
  }
})

test('createSeed is deterministic', () => {
  assert.deepEqual(createSeed(), createSeed())
})
