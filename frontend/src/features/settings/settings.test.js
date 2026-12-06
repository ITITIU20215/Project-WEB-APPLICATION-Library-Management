import test from 'node:test'
import assert from 'node:assert/strict'
import {
  checkValue,
  groupSettings,
  isChanged,
  toApiValue,
  toNumber,
} from './settings.js'

const s = (key, value, type = 'INT', min = 1, max = 90) => ({
  key,
  value: String(value),
  type,
  min,
  max,
})

test('groupSettings orders the BR-1 keys into loans, fines and holds', () => {
  const groups = groupSettings([
    s('hold.pickup.days', 3),
    s('fine.per.day', 5000, 'DECIMAL', 0, 1000000),
    s('loan.max.renewals', 2),
    s('loan.period.days', 14),
    s('loan.max.active', 5),
    s('fine.block.threshold', 50000, 'DECIMAL', 0, 10000000),
  ])
  assert.deepEqual(
    groups.map((g) => [g.key, g.items.map((i) => i.key)]),
    [
      ['loans', ['loan.period.days', 'loan.max.active', 'loan.max.renewals']],
      ['fines', ['fine.per.day', 'fine.block.threshold']],
      ['holds', ['hold.pickup.days']],
    ],
  )
  assert.equal(groups[0].items[0].unit, 'days')
  assert.equal(groups[1].items[0].unit, 'money')
})

test('groupSettings keeps unknown keys in an other group and drops empty groups', () => {
  const groups = groupSettings([
    s('loan.period.days', 14),
    { ...s('hold.max.open', 3), description: 'Max open holds' },
  ])
  assert.deepEqual(
    groups.map((g) => g.key),
    ['loans', 'other'],
  )
  assert.equal(groups[1].items[0].known, false)
  assert.equal(groups[1].items[0].description, 'Max open holds')
  assert.deepEqual(groupSettings(undefined), [])
})

test('toNumber reads the string values of the API', () => {
  assert.equal(toNumber('21'), 21)
  assert.equal(toNumber('5000.00'), 5000)
  assert.equal(toNumber(''), null)
  assert.equal(toNumber(null), null)
  assert.equal(toNumber('abc'), null)
})

test('checkValue applies type and range (BR-3)', () => {
  const period = s('loan.period.days', 14)
  assert.equal(checkValue(period, 21), null)
  assert.equal(checkValue(period, 1), null)
  assert.equal(checkValue(period, 90), null)
  assert.deepEqual(checkValue(period, null), { code: 'required' })
  assert.deepEqual(checkValue(period, 2.5), { code: 'integer' })
  assert.deepEqual(checkValue(period, 0), {
    code: 'range',
    params: { min: 1, max: 90 },
  })
  assert.deepEqual(checkValue(period, 91).code, 'range')
  const fine = s('fine.per.day', 5000, 'DECIMAL', '0', '1000000')
  assert.equal(checkValue(fine, 0), null)
  assert.equal(checkValue(fine, 2500.5), null)
  assert.deepEqual(checkValue(fine, 1000001), {
    code: 'range',
    params: { min: 0, max: 1000000 },
  })
})

test('isChanged compares the draft with the saved value', () => {
  const period = s('loan.period.days', 14)
  assert.equal(isChanged(period, 14), false)
  assert.equal(isChanged(period, 21), true)
  assert.equal(isChanged(period, null), true)
  assert.equal(isChanged({ ...period, value: '' }, null), false)
  assert.equal(isChanged(s('fine.per.day', '5000.00', 'DECIMAL'), 5000), false)
  assert.equal(toApiValue(21), '21')
})
