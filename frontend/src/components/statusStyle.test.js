import test from 'node:test'
import assert from 'node:assert/strict'
import { statusStyle } from './statusStyle.js'

const cases = [
  ['loan', 'OVERDUE', 'danger'],
  ['loan', 'ACTIVE', 'success'],
  ['loan', 'RETURNED', 'default'],
  ['reservation', 'READY', 'success'],
  ['reservation', 'PENDING', 'info'],
  ['reservation', 'EXPIRED', 'default'],
  ['fine', 'UNPAID', 'danger'],
  ['fine', 'PAID', 'success'],
  ['fine', 'WAIVED', 'default'],
  ['copy', 'AVAILABLE', 'success'],
  ['copy', 'ON_LOAN', 'warning'],
  ['copy', 'LOST', 'danger'],
  ['user', 'ACTIVE', 'success'],
  ['user', 'DEACTIVATED', 'default'],
]
for (const [kind, status, expected] of cases) {
  test(`${kind}.${status} -> ${expected}`, () => {
    assert.equal(statusStyle(kind, status), expected)
  })
}

test('unknown status or kind is default', () => {
  assert.equal(statusStyle('loan', 'NOPE'), 'default')
  assert.equal(statusStyle('nope', 'ACTIVE'), 'default')
})
