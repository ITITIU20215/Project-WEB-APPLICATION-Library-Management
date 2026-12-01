import test from 'node:test'
import assert from 'node:assert/strict'
import { detailRows } from './auditView.js'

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
