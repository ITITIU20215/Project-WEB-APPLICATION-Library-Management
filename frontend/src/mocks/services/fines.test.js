import test from 'node:test'
import assert from 'node:assert/strict'
import { createSeed } from '../seed.js'
import { isBlocked, outstanding, recordPayment, waiveFine } from './fines.js'

const setup = () => {
  const db = createSeed()
  const user = (email) => db.users.find((u) => u.email === email)
  const member = user('member@demo.local')
  const fine = db.fines.find((f) => f.memberId === member.id)
  return { db, user, member, fine, staff: user('librarian@demo.local') }
}

test('outstanding sums unpaid fines minus payments; isBlocked uses the threshold', () => {
  const { db, user, member, fine, staff } = setup()
  const blocked = user('blocked@demo.local')
  assert.equal(outstanding(db, member.id), 20000)
  assert.equal(isBlocked(db, member.id), false)
  assert.equal(outstanding(db, blocked.id), 60000)
  assert.equal(isBlocked(db, blocked.id), true)
  recordPayment(db, {
    fineId: fine.id,
    amount: 5000,
    method: 'CASH',
    staffId: staff.id,
  })
  assert.equal(outstanding(db, member.id), 15000)
})

test('a payment above the outstanding amount throws 400', () => {
  const { db, fine, staff } = setup()
  assert.throws(
    () =>
      recordPayment(db, {
        fineId: fine.id,
        amount: 20001,
        method: 'CASH',
        staffId: staff.id,
      }),
    (err) => err.status === 400 && err.code === 'PAYMENT_EXCEEDS_BALANCE',
  )
  assert.equal(fine.status, 'UNPAID')
})

test('invalid amount or method is a validation error', () => {
  const { db, fine, staff } = setup()
  for (const bad of [
    { amount: 0, method: 'CASH' },
    { amount: 'x', method: 'CASH' },
    { amount: 1000, method: 'CARD' },
  ]) {
    assert.throws(
      () => recordPayment(db, { fineId: fine.id, staffId: staff.id, ...bad }),
      (err) => err.status === 400 && err.fieldErrors.length > 0,
    )
  }
})

test('partial payment keeps UNPAID, full payment sets PAID, then 409', () => {
  const { db, fine, staff } = setup()
  const pay = (amount) =>
    recordPayment(db, {
      fineId: fine.id,
      amount,
      method: 'TRANSFER',
      staffId: staff.id,
    })
  pay(10000)
  assert.equal(fine.status, 'UNPAID')
  const { payment } = pay(10000)
  assert.equal(fine.status, 'PAID')
  assert.equal(payment.receivedBy, staff.id)
  assert.equal(db.auditLogs.at(-1).action, 'FINE_PAYMENT')
  assert.throws(
    () => pay(1),
    (err) => err.status === 409 && err.code === 'FINE_NOT_UNPAID',
  )
})

test('waiveFine sets WAIVED and stores the reason; reason is required', () => {
  const { db, user, fine } = setup()
  const admin = user('admin@demo.local')
  assert.throws(
    () => waiveFine(db, { fineId: fine.id, reason: '  ', adminId: admin.id }),
    (err) => err.status === 400,
  )
  waiveFine(db, { fineId: fine.id, reason: 'Sick leave', adminId: admin.id })
  assert.equal(fine.status, 'WAIVED')
  assert.equal(fine.waiveReason, 'Sick leave')
  assert.equal(fine.waivedBy, admin.id)
  assert.equal(outstanding(db, fine.memberId), 0)
  assert.equal(db.auditLogs.at(-1).action, 'FINE_WAIVED')
})
