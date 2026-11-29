import test from 'node:test'
import assert from 'node:assert/strict'
import {
  DEFAULT_QUERY,
  parseSearchQuery,
  sortKeyOf,
  toApiParams,
  toSearchParams,
} from './searchQuery.js'

const parse = (qs, overrides) =>
  parseSearchQuery(new URLSearchParams(qs), overrides)

test('a full query string parses to the expected object', () => {
  assert.deepEqual(
    parse('?q=giáo trình&category=1&available=true&sort=newest&page=2'),
    {
      q: 'giáo trình',
      categoryId: 1,
      language: null,
      yearFrom: null,
      yearTo: null,
      availableOnly: true,
      sort: 'newest',
      page: 2,
      size: 20,
    },
  )
})

test('an empty query string gives the defaults', () => {
  assert.deepEqual(parse(''), DEFAULT_QUERY)
})

test('parsing and serialising again gives the same params', () => {
  const qs =
    'q=gi%C3%A1o+tr%C3%ACnh&category=1&language=vi&yearFrom=2010&yearTo=2020&available=true&sort=newest&page=2&size=50'
  assert.equal(toSearchParams(parse(qs)).toString(), qs)
  const again = parse(toSearchParams(parse(qs)).toString())
  assert.deepEqual(again, parse(qs))
})

test('defaults are left out of the URL', () => {
  assert.equal(toSearchParams(DEFAULT_QUERY).toString(), '')
})

test('unknown params are dropped', () => {
  const p = toSearchParams(parse('?q=clean&utm_source=mail&foo=bar'))
  assert.equal(p.toString(), 'q=clean')
})

test('only one category is kept (F05 takes a single categoryId)', () => {
  assert.equal(parse('?category=1&category=3').categoryId, 1)
})

test('invalid values are dropped instead of reaching the API', () => {
  const q = parse(
    '?category=abc&language=fr&yearFrom=19x&yearTo=-5&available=yes&sort=price&page=-1&size=0',
  )
  assert.deepEqual(q, DEFAULT_QUERY)
})

test('q is trimmed and cut to 100 characters', () => {
  assert.equal(parse(`?q=  ${'a'.repeat(120)}  `).q, 'a'.repeat(100))
})

test('a reversed year range is swapped', () => {
  const q = parse('?yearFrom=2020&yearTo=2010')
  assert.equal(q.yearFrom, 2010)
  assert.equal(q.yearTo, 2020)
})

test('a route category overrides a missing URL category', () => {
  assert.equal(parse('', { categoryId: '3' }).categoryId, 3)
  assert.equal(parse('?category=2', { categoryId: '3' }).categoryId, 3)
})

test('size is capped at 100', () => {
  assert.equal(parse('?size=500').size, 100)
})

test('sortKeyOf falls back to relevance with q and newest without', () => {
  assert.equal(sortKeyOf({ ...DEFAULT_QUERY, q: 'x' }), 'relevance')
  assert.equal(sortKeyOf(DEFAULT_QUERY), 'newest')
  assert.equal(sortKeyOf({ ...DEFAULT_QUERY, sort: 'title' }), 'title')
})

test('toApiParams maps to the F05 parameter names and sort values', () => {
  assert.deepEqual(
    toApiParams(
      parse(
        '?q=clean&category=1&language=en&yearFrom=2000&yearTo=2020&available=true&sort=popular&page=1',
      ),
    ),
    {
      q: 'clean',
      categoryId: 1,
      language: 'en',
      yearFrom: 2000,
      yearTo: 2020,
      available: true,
      sort: 'popularity,desc',
      page: 1,
      size: 20,
    },
  )
  assert.deepEqual(toApiParams(DEFAULT_QUERY), { page: 0, size: 20 })
})
