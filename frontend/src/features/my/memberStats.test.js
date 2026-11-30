import test from 'node:test'
import assert from 'node:assert/strict'
import {
  fineLevel,
  menuBadges,
  renewBlockReason,
  settingValue,
  splitHolds,
} from './memberStats.js'

const loan = (extra) => ({
  status: 'ACTIVE',
  overdue: false,
  renewCount: 0,
  canRenew: false,
  ...extra,
})

test('renewBlockReason explains why canRenew is false (F06 BR order)', () => {
  const ctx = { maxRenewals: 2, blocked: false }
  assert.equal(renewBlockReason(loan({ canRenew: true }), ctx), null)
  assert.equal(renewBlockReason(loan({ status: 'RETURNED' }), ctx), null)
  assert.equal(
    renewBlockReason(loan({ overdue: true, renewCount: 2 }), ctx),
    'overdue',
  )
  assert.equal(renewBlockReason(loan({ renewCount: 2 }), ctx), 'limit')
  assert.equal(renewBlockReason(loan({}), { ...ctx, blocked: true }), 'fines')
  assert.equal(renewBlockReason(loan({}), ctx), 'reserved')
})

const hold = (id, status, extra = {}) => ({
  id,
  status,
  queuePosition: null,
  createdAt: `2026-11-${String(id).padStart(2, '0')}T00:00:00Z`,
  ...extra,
})

test('menuBadges counts overdue loans and READY holds', () => {
  assert.deepEqual(
    menuBadges({ content: [{ overdue: true }, { overdue: false }] }, [
      hold(1, 'READY'),
      hold(2, 'PENDING'),
      hold(3, 'READY'),
      hold(4, 'CANCELLED'),
    ]),
    { overdueLoans: 1, readyHolds: 2 },
  )
  assert.deepEqual(menuBadges(null, null), { overdueLoans: 0, readyHolds: 0 })
})

test('splitHolds puts READY first, then PENDING by queue position', () => {
  const { open, past } = splitHolds([
    hold(1, 'PENDING', { queuePosition: 3 }),
    hold(2, 'FULFILLED'),
    hold(3, 'READY'),
    hold(4, 'PENDING', { queuePosition: 1 }),
    hold(5, 'EXPIRED'),
    hold(6, 'CANCELLED'),
  ])
  assert.deepEqual(
    open.map((h) => h.id),
    [3, 4, 1],
  )
  assert.deepEqual(
    past.map((h) => h.id),
    [6, 5, 2],
  )
})

test('fineLevel warns from 70 % and blocks at the threshold', () => {
  assert.deepEqual(fineLevel(20000, 50000), {
    percent: 40,
    warn: false,
    blocked: false,
  })
  assert.equal(fineLevel(35000, 50000).warn, true)
  assert.deepEqual(fineLevel(55000, 50000), {
    percent: 100,
    warn: true,
    blocked: true,
  })
  assert.deepEqual(fineLevel(0, 0), { percent: 0, warn: false, blocked: false })
})

test('settingValue reads a numeric setting or returns the fallback', () => {
  const list = [
    { key: 'loan.max.active', value: '5' },
    { key: 'bad', value: 'x' },
  ]
  assert.equal(settingValue(list, 'loan.max.active', 1), 5)
  assert.equal(settingValue(list, 'bad', 7), 7)
  assert.equal(settingValue(null, 'loan.max.active', 9), 9)
})
