import test from 'node:test'
import assert from 'node:assert/strict'
import { createSeed } from '../seed.js'
import { AUDIT_ACTIONS, listAuditLogs } from './audit.js'
import { recordPayment } from './fines.js'

const params = (qs) => new URLSearchParams(qs)

test('the seed has checkout, return and payment entries with known actions', () => {
  const db = createSeed()
  const actions = new Set(db.auditLogs.map((e) => e.action))
  for (const a of ['LOAN_CHECKOUT', 'LOAN_RETURN', 'FINE_PAYMENT']) {
    assert.ok(actions.has(a), a)
  }
  assert.ok([...actions].every((a) => AUDIT_ACTIONS.includes(a)))
})

test('entries come newest first with the actor name', () => {
  const db = createSeed()
  const { content } = listAuditLogs(db, params('size=50'))
  const times = content.map((e) => e.createdAt)
  assert.deepEqual(times, [...times].sort().reverse())
  assert.ok(content.every((e) => e.actor?.fullName))
})

test('filters by record, action and date range', () => {
  const db = createSeed()
  const staff = db.users.find((u) => u.email === 'librarian@demo.local')
  const { fine } = recordPayment(db, {
    fineId: db.fines.find((f) => f.status === 'UNPAID').id,
    amount: 5000,
    method: 'CASH',
    staffId: staff.id,
  })
  const page = listAuditLogs(db, params(`entityType=FINE&entityId=${fine.id}`))
  assert.equal(page.totalElements, 1)
  assert.deepEqual(page.content[0].details, { amount: 5000, method: 'CASH' })

  const returns = listAuditLogs(
    db,
    params('action=LOAN_RETURN&from=2026-11-10&to=2026-11-12&size=100'),
  )
  assert.ok(returns.totalElements > 0)
  assert.ok(
    returns.content.every(
      (e) =>
        e.action === 'LOAN_RETURN' &&
        e.createdAt.slice(0, 10) >= '2026-11-10' &&
        e.createdAt.slice(0, 10) <= '2026-11-12',
    ),
  )
  assert.throws(
    () => listAuditLogs(db, params('from=2026-11-12&to=2026-11-10')),
    (e) => e.status === 400 && e.code === 'INVALID_DATE_RANGE',
  )
})
