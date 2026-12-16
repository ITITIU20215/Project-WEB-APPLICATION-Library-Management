import test from 'node:test'
import assert from 'node:assert/strict'
import { canCheckOutCopy, memberDeskStatus, returnOutcome } from './deskView.js'

const loan = (overdue) => ({ id: 1, overdue })
// Same shape as GET /users/{id}/fines/summary (FineSummaryResponse).
const fines = (outstandingBalance, blocked) => ({
  outstandingBalance,
  blockThreshold: 50000,
  blocked,
})

test('memberDeskStatus counts loans and lists warnings in priority order', () => {
  const ok = memberDeskStatus({
    member: { status: 'ACTIVE' },
    activeLoans: [loan(false), loan(false)],
    fines: fines(20000, false),
    maxLoans: 5,
  })
  assert.deepEqual(ok, {
    activeCount: 2,
    maxLoans: 5,
    overdueCount: 0,
    outstanding: 20000,
    threshold: 50000,
    warnings: [],
  })

  const bad = memberDeskStatus({
    member: { status: 'DEACTIVATED' },
    activeLoans: [
      loan(true),
      loan(false),
      loan(true),
      loan(false),
      loan(false),
    ],
    fines: fines(60000, true),
    maxLoans: 5,
  })
  assert.equal(bad.overdueCount, 2)
  assert.deepEqual(bad.warnings, ['inactive', 'blocked', 'limit', 'overdue'])
})

test('memberDeskStatus copes with missing data', () => {
  const s = memberDeskStatus({ member: { status: 'ACTIVE' } })
  assert.equal(s.activeCount, 0)
  assert.equal(s.outstanding, 0)
  assert.deepEqual(s.warnings, [])
})

test('canCheckOutCopy allows AVAILABLE, or ON_HOLD (the server checks for whom)', () => {
  assert.equal(canCheckOutCopy({ status: 'AVAILABLE' }), true)
  assert.equal(canCheckOutCopy({ status: 'ON_HOLD' }), true)
  for (const status of ['ON_LOAN', 'LOST', 'DAMAGED', 'WITHDRAWN'])
    assert.equal(canCheckOutCopy({ status }), false, status)
})

test('returnOutcome: on time, overdue with fine, held for the next member', () => {
  assert.deepEqual(returnOutcome({ fine: null, reservation: null }), {
    tone: 'success',
    onTime: true,
    fine: null,
    heldFor: null,
  })
  const late = returnOutcome({
    fine: { id: 4, amount: 35000 },
    reservation: null,
  })
  assert.equal(late.tone, 'danger')
  assert.equal(late.onTime, false)
  assert.equal(late.fine.amount, 35000)

  const held = returnOutcome({
    fine: null,
    reservation: { member: { fullName: 'Trần Minh Anh' } },
  })
  assert.equal(held.tone, 'info')
  assert.equal(held.heldFor, 'Trần Minh Anh')

  const both = returnOutcome({
    fine: { amount: 5000 },
    reservation: { member: { fullName: 'B' } },
  })
  assert.equal(both.tone, 'danger')
  assert.equal(both.heldFor, 'B')
})
