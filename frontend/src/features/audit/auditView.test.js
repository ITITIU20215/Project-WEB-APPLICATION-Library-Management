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
  assert.deepEqual(detailRows({ email: 'a@x.vn', role: 'LIBRARIAN' }), [
    { key: 'email', value: 'a@x.vn', kind: 'text' },
    { key: 'role', value: 'LIBRARIAN', kind: 'role' },
  ])
})

test('the action says what from and to hold', () => {
  const change = (action, from, to) =>
    detailRows({ from, to }, action).map((r) => r.kind)
  assert.deepEqual(change('USER_ROLE_CHANGED', 'MEMBER', 'LIBRARIAN'), [
    'role',
    'role',
  ])
  assert.deepEqual(change('USER_STATUS_CHANGED', 'ACTIVE', 'DEACTIVATED'), [
    'userStatus',
    'userStatus',
  ])
  assert.deepEqual(change('COPY_STATUS_CHANGED', 'AVAILABLE', 'DAMAGED'), [
    'copyStatus',
    'copyStatus',
  ])
  // Without a known action, from and to stay plain text.
  assert.deepEqual(change(undefined, 'ACTIVE', 'DEACTIVATED'), ['text', 'text'])
})

test('a setting change carries the setting and its unit', () => {
  assert.deepEqual(
    detailRows(
      { key: 'loan.period.days', from: '14', to: '21' },
      'SETTING_CHANGED',
    ),
    [
      { key: 'key', value: 'loan.period.days', kind: 'setting' },
      { key: 'from', value: '14', kind: 'settingValue', unit: 'days' },
      { key: 'to', value: '21', kind: 'settingValue', unit: 'days' },
    ],
  )
  assert.deepEqual(
    detailRows({ key: 'fine.per.day', to: '7000' }, 'SETTING_CHANGED')[1],
    { key: 'to', value: '7000', kind: 'settingValue', unit: 'money' },
  )
  assert.deepEqual(
    detailRows({ key: 'later.key', to: '3' }, 'SETTING_CHANGED')[1],
    { key: 'to', value: '3', kind: 'settingValue', unit: null },
  )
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
