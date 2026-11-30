import test from 'node:test'
import assert from 'node:assert/strict'
import { paginate } from './paging.js'

const items = Array.from({ length: 45 }, (_, i) => ({ title: `T${i}`, n: i }))

test('page=1&size=20 returns the second slice', () => {
  const r = paginate(items, new URLSearchParams('page=1&size=20'))
  assert.equal(r.content.length, 20)
  assert.equal(r.content[0].n, 20)
  assert.equal(r.totalPages, 3)
  assert.equal(r.totalElements, 45)
  assert.equal(r.page, 1)
})

test('size is capped at 100', () => {
  assert.equal(paginate(items, new URLSearchParams('size=500')).size, 100)
})

test('defaults to page 0, size 20', () => {
  const r = paginate(items, new URLSearchParams())
  assert.equal(r.page, 0)
  assert.equal(r.size, 20)
})

test('sort=title,desc orders descending', () => {
  const r = paginate(items, new URLSearchParams('sort=title,desc&size=3'))
  assert.deepEqual(
    r.content.map((x) => x.title),
    ['T9', 'T8', 'T7'],
  )
})
