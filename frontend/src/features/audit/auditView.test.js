import test from 'node:test'
import assert from 'node:assert/strict'
import { AUDIT_ACTIONS as MOCK_ACTIONS } from '../../mocks/services/audit.js'
import {
  AUDIT_ACTIONS,
  detailRows,
  readAuditFilters,
  recordId,
} from './auditView.js'

test('details become typed rows, without empty values', () => {
  assert.deepEqual(
    detailRows({ amount: 35000, method: 'CASH', fineId: null }),
    [
      { key: 'amount', value: 35000, kind: 'money' },
      { key: 'method', value: 'CASH', kind: 'method' },
    ],
  )
  assert.deepEqual(detailRows({ from: 'ACTIVE', to: 'DEACTIVATED' }), [
    { key: 'from', value: 'ACTIVE', kind: 'userStatus' },
    { key: 'to', value: 'DEACTIVATED', kind: 'userStatus' },
  ])
  assert.deepEqual(detailRows({ key: 'loan.period.days', from: '14' }), [
    { key: 'key', value: 'loan.period.days', kind: 'text' },
    { key: 'from', value: '14', kind: 'text' },
  ])
})

test('no details give no rows', () => {
  assert.deepEqual(detailRows(null), [])
  assert.deepEqual(detailRows('text'), [])
})

test('the filters keep known values only', () => {
  const q = (s) => readAuditFilters(new URLSearchParams(s))
  assert.deepEqual(
    q(
      'actorId=3&action=FINE_WAIVED&entityType=FINE&entityId=12&from=2026-12-01&to=2026-12-03&page=2',
    ),
    {
      actorId: 3,
      action: 'FINE_WAIVED',
      entityType: 'FINE',
      entityId: 12,
      from: '2026-12-01',
      to: '2026-12-03',
    },
  )
  assert.deepEqual(
    q('actorId=abc&action=DROP&entityType=x&entityId=0&from=01/12/2026'),
    {},
  )
  assert.deepEqual(q('from=2026-12-03&to=2026-12-01'), {})
  assert.deepEqual(q('to=2026-12-01'), { to: '2026-12-01' })
})

test('the action list matches the mock', () => {
  assert.deepEqual(AUDIT_ACTIONS, MOCK_ACTIONS)
})

test('a setting entry shows its key as the record id', () => {
  assert.equal(recordId({ entityType: 'LOAN', entityId: 7 }), 7)
  assert.equal(
    recordId({
      entityType: 'SETTING',
      entityId: null,
      details: { key: 'loan.period.days' },
    }),
    'loan.period.days',
  )
})
