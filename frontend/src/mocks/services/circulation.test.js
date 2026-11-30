import test from 'node:test'
import assert from 'node:assert/strict'
import { createSeed } from '../seed.js'
import { checkout, returnCopy, renew, toLoanResponse } from './circulation.js'
import { isBlocked } from './fines.js'

const user = (db, email) => db.users.find((u) => u.email === email)
const copy = (db, barcode) => db.copies.find((c) => c.barcode === barcode)
const loanOf = (db, barcode) =>
  db.loans.find((l) => l.copyId === copy(db, barcode).id && !l.returnedAt)

function setup() {
  const db = createSeed()
  return {
    db,
    member: user(db, 'member@demo.local'),
    staff: user(db, 'librarian@demo.local'),
  }
}

const rejects = (fn, expected) =>
  assert.throws(fn, (err) => {
    for (const [key, value] of Object.entries(expected)) {
      assert.deepEqual(err[key], value, key)
    }
    return true
  })

test('checkout creates an ACTIVE loan due in 14 days and puts the copy ON_LOAN', () => {
  const { db, member, staff } = setup()
  const loan = checkout(db, {
    memberId: member.id,
    barcode: ' iu-002931\n',
    staffId: staff.id,
  })
  assert.equal(loan.status, 'ACTIVE')
  assert.equal(loan.dueDate, '2026-12-13')
  assert.equal(loan.renewCount, 0)
  assert.equal(loan.issuedBy, staff.id)
  assert.equal(copy(db, 'IU-002931').status, 'ON_LOAN')
  assert.equal(db.auditLogs.at(-1).action, 'LOAN_CHECKOUT')
})

test('a 6th active loan throws LOAN_LIMIT_REACHED', () => {
  const { db, member, staff } = setup()
  const free = db.copies.filter((c) => c.status === 'AVAILABLE')
  // The member has 3 active loans; reach 5 first.
  for (const c of free.slice(0, 2)) {
    checkout(db, { memberId: member.id, barcode: c.barcode, staffId: staff.id })
  }
  rejects(
    () =>
      checkout(db, {
        memberId: member.id,
        barcode: free[2].barcode,
        staffId: staff.id,
      }),
    { status: 409, code: 'LOAN_LIMIT_REACHED', params: { limit: 5 } },
  )
})

test('checkout to a blocked member throws FINES_OVER_LIMIT (403)', () => {
  const { db, staff } = setup()
  const blocked = user(db, 'blocked@demo.local')
  rejects(
    () =>
      checkout(db, {
        memberId: blocked.id,
        barcode: 'IU-002931',
        staffId: staff.id,
      }),
    {
      status: 403,
      code: 'FINES_OVER_LIMIT',
      params: { outstanding: 60000, limit: 50000 },
    },
  )
})

test('checkout of an ON_LOAN copy throws COPY_NOT_AVAILABLE, unknown barcode COPY_NOT_FOUND', () => {
  const { db, member, staff } = setup()
  const base = { memberId: member.id, staffId: staff.id }
  rejects(() => checkout(db, { ...base, barcode: 'IU-004512' }), {
    status: 409,
    code: 'COPY_NOT_AVAILABLE',
  })
  rejects(() => checkout(db, { ...base, barcode: 'IU-999999' }), {
    status: 404,
    code: 'COPY_NOT_FOUND',
  })
})

test('returning IU-003388 fines 7 days (35 000) and blocks the member', () => {
  const { db, member, staff } = setup()
  assert.equal(isBlocked(db, member.id), false)
  const { loan, fine, reservation } = returnCopy(db, {
    barcode: 'IU-003388',
    staffId: staff.id,
  })
  assert.equal(loan.status, 'RETURNED')
  assert.equal(loan.returnedTo, staff.id)
  assert.equal(fine.amount, 35000)
  assert.equal(fine.daysOverdue, 7)
  assert.equal(reservation, null)
  assert.equal(copy(db, 'IU-003388').status, 'AVAILABLE')
  assert.equal(isBlocked(db, member.id), true)
})

test('returning an on-time copy creates no fine; a second return throws NO_ACTIVE_LOAN', () => {
  const { db, staff } = setup()
  const result = returnCopy(db, { barcode: 'IU-004512', staffId: staff.id })
  assert.equal(result.fine, null)
  rejects(() => returnCopy(db, { barcode: 'IU-004512', staffId: staff.id }), {
    status: 409,
    code: 'NO_ACTIVE_LOAN',
  })
})

test('returning IU-000402 readies the member hold for 3 days and notifies them', () => {
  const { db, member, staff } = setup()
  const { reservation } = returnCopy(db, {
    barcode: 'IU-000402',
    staffId: staff.id,
  })
  assert.equal(reservation.memberId, member.id)
  assert.equal(reservation.status, 'READY')
  assert.equal(reservation.expiresAt, '2026-12-02')
  assert.equal(reservation.copyId, copy(db, 'IU-000402').id)
  assert.equal(copy(db, 'IU-000402').status, 'ON_HOLD')
  const note = db.notifications.find(
    (n) => n.userId === member.id && n.type === 'HOLD_READY',
  )
  assert.equal(note.reservationId, reservation.id)
  assert.equal(note.read, false)
})

test('a held copy can only be checked out to the member it is held for', () => {
  const { db, member, staff } = setup()
  returnCopy(db, { barcode: 'IU-000402', staffId: staff.id })
  const other = user(db, 'member01@demo.local')
  rejects(
    () =>
      checkout(db, {
        memberId: other.id,
        barcode: 'IU-000402',
        staffId: staff.id,
      }),
    { status: 409, code: 'COPY_NOT_AVAILABLE' },
  )
  checkout(db, { memberId: member.id, barcode: 'IU-000402', staffId: staff.id })
  const hold = db.reservations.find(
    (r) => r.memberId === member.id && r.copyId === copy(db, 'IU-000402').id,
  )
  assert.equal(hold.status, 'FULFILLED')
  assert.equal(copy(db, 'IU-000402').status, 'ON_LOAN')
})

test('renewing the IU-001207 loan moves the due date to today + 14', () => {
  const { db, member } = setup()
  const loan = renew(db, {
    loanId: loanOf(db, 'IU-001207').id,
    user: member,
  })
  assert.equal(loan.dueDate, '2026-12-13')
  assert.equal(loan.renewCount, 2)
  assert.equal(db.auditLogs.at(-1).action, 'LOAN_RENEW')
})

test('renewing a loan with a pending hold throws BOOK_RESERVED', () => {
  const { db, member } = setup()
  rejects(
    () => renew(db, { loanId: loanOf(db, 'IU-004512').id, user: member }),
    { status: 409, code: 'BOOK_RESERVED' },
  )
})

test('renewing an overdue loan throws LOAN_OVERDUE', () => {
  const { db, member } = setup()
  rejects(
    () => renew(db, { loanId: loanOf(db, 'IU-003388').id, user: member }),
    { status: 409, code: 'LOAN_OVERDUE' },
  )
})

test('renewing past the renewal limit throws RENEWAL_LIMIT_REACHED', () => {
  const { db, member } = setup()
  const loan = loanOf(db, 'IU-001207')
  renew(db, { loanId: loan.id, user: member })
  rejects(() => renew(db, { loanId: loan.id, user: member }), {
    status: 409,
    code: 'RENEWAL_LIMIT_REACHED',
    params: { limit: 2 },
  })
})

test('renewing another member loan throws NOT_OWNER (403); staff may renew', () => {
  const { db, staff } = setup()
  const other = user(db, 'member01@demo.local')
  const id = loanOf(db, 'IU-001207').id
  rejects(() => renew(db, { loanId: id, user: other }), {
    status: 403,
    code: 'NOT_OWNER',
  })
  assert.equal(renew(db, { loanId: id, user: staff }).renewCount, 2)
})

test('toLoanResponse computes overdue, daysOverdue and canRenew from the clock', () => {
  const { db } = setup()
  const overdue = toLoanResponse(db, loanOf(db, 'IU-003388'))
  assert.equal(overdue.overdue, true)
  assert.equal(overdue.daysOverdue, 7)
  assert.equal(overdue.canRenew, false)
  const ok = toLoanResponse(db, loanOf(db, 'IU-001207'))
  assert.equal(ok.overdue, false)
  assert.equal(ok.canRenew, true)
  assert.equal(ok.copy.barcode, 'IU-001207')
  assert.equal(ok.member.email, 'member@demo.local')
  assert.equal(toLoanResponse(db, loanOf(db, 'IU-004512')).canRenew, false)
})
