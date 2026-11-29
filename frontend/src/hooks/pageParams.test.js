import test from 'node:test'
import assert from 'node:assert/strict'
import { readPageParams, writePageParams } from './pageParams.js'

test('reads page and size', () => {
  assert.deepEqual(readPageParams(new URLSearchParams('?page=2&size=50')), {
    page: 2,
    size: 50,
  })
})

test('falls back on invalid values', () => {
  assert.deepEqual(readPageParams(new URLSearchParams('?page=-1&size=abc')), {
    page: 0,
    size: 20,
  })
  assert.deepEqual(readPageParams(new URLSearchParams('')), {
    page: 0,
    size: 20,
  })
})

test('caps size at 100', () => {
  assert.equal(readPageParams(new URLSearchParams('?size=1000')).size, 100)
})

test('write keeps other params', () => {
  const next = writePageParams(new URLSearchParams('?q=abc&tab=x'), {
    page: 3,
    size: 50,
  })
  assert.equal(next.get('q'), 'abc')
  assert.equal(next.get('tab'), 'x')
  assert.equal(next.get('page'), '3')
  assert.equal(next.get('size'), '50')
})
