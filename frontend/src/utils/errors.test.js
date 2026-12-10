import test from 'node:test'
import assert from 'node:assert/strict'
import { errorMessage, toFormFields } from './errors.js'

const t = (k, p) =>
  k === 'errors:LOAN_LIMIT_REACHED' ? 'Đã đạt giới hạn ' + p.limit : k
const exists = (k) => k === 'errors:LOAN_LIMIT_REACHED'

test('known code is translated with params', () => {
  const err = {
    response: { data: { code: 'LOAN_LIMIT_REACHED', params: { limit: 5 } } },
  }
  assert.equal(errorMessage(err, t, exists), 'Đã đạt giới hạn 5')
})

test('unknown code falls back to message', () => {
  const err = { response: { data: { code: 'NOPE', message: 'X' } } }
  assert.equal(errorMessage(err, t, exists), 'X')
})

test('a 403 without a known code gives forbidden', () => {
  const err = { response: { status: 403, data: { message: 'Access denied' } } }
  assert.equal(errorMessage(err, t, exists), 'errors:forbidden')
})

test('no response gives network', () => {
  assert.equal(errorMessage(new Error('Network'), t, exists), 'errors:network')
})

test('toFormFields', () => {
  assert.deepEqual(toFormFields([{ field: 'email', message: 'm' }]), [
    { name: 'email', errors: ['m'] },
  ])
  assert.deepEqual(toFormFields(undefined), [])
})
