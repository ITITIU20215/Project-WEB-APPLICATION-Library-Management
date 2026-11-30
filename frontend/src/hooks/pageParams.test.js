import test from 'node:test'
import assert from 'node:assert/strict'
import {
  readFilters,
  readPageParams,
  writeFilterParam,
  writePageParams,
} from './pageParams.js'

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

test('a filter change goes back to the first page', () => {
  const next = writeFilterParam(
    new URLSearchParams('?status=ACTIVE&page=3&size=50'),
    'memberId',
    7,
  )
  assert.equal(next.toString(), 'status=ACTIVE&size=50&memberId=7')
  const cleared = writeFilterParam(next, 'status', null)
  assert.equal(cleared.has('status'), false)
  assert.equal(
    writeFilterParam(cleared, 'overdue', false).has('overdue'),
    false,
  )
})

test('readFilters keeps only valid values', () => {
  const sp = new URLSearchParams(
    '?status=UNPAID&q=%20%20&memberId=abc&bookId=4&overdue=true&x=1',
  )
  assert.deepEqual(
    readFilters(sp, {
      strings: ['status', 'q'],
      ids: ['memberId', 'bookId'],
      flags: ['overdue'],
    }),
    { status: 'UNPAID', bookId: 4, overdue: true },
  )
})
