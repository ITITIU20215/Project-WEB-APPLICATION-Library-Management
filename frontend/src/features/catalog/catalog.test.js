import test from 'node:test'
import assert from 'node:assert/strict'
import {
  filterByName,
  foldText,
  isNameConflict,
  sortByName,
  tabOfPath,
  toCatalogBody,
  toRowValues,
} from './catalog.js'

test('tabOfPath reads the last segment and falls back to authors', () => {
  assert.equal(tabOfPath('/staff/catalog/categories'), 'categories')
  assert.equal(tabOfPath('/staff/catalog/publishers/'), 'publishers')
  assert.equal(tabOfPath('/staff/catalog/authors'), 'authors')
  assert.equal(tabOfPath('/staff/catalog'), 'authors')
  assert.equal(tabOfPath(undefined), 'authors')
})

test('foldText drops Vietnamese marks and case', () => {
  assert.equal(foldText('  NXB Giáo dục Việt Nam '), 'nxb giao duc viet nam')
  assert.equal(foldText('Đại học'), 'dai hoc')
  assert.equal(foldText(null), '')
})

test('filterByName matches part of the name without marks', () => {
  const items = [
    { id: 1, name: 'NXB Giáo dục Việt Nam' },
    { id: 2, name: 'Pearson' },
  ]
  assert.deepEqual(
    filterByName(items, 'giao duc').map((i) => i.id),
    [1],
  )
  assert.equal(filterByName(items, '  '), items)
})

test('sortByName orders by Vietnamese collation', () => {
  assert.deepEqual(
    sortByName([{ name: 'Đức' }, { name: 'An' }, { name: 'Dũng' }]).map(
      (i) => i.name,
    ),
    ['An', 'Dũng', 'Đức'],
  )
})

test('toCatalogBody trims and sends a blank second field as null', () => {
  assert.deepEqual(toCatalogBody('authors', { name: ' A ', bio: '  ' }), {
    name: 'A',
    bio: null,
  })
  assert.deepEqual(
    toCatalogBody('categories', { name: 'Toán', description: ' Đại số ' }),
    { name: 'Toán', description: 'Đại số' },
  )
  assert.deepEqual(toCatalogBody('publishers', { name: 'Wiley', bio: 'x' }), {
    name: 'Wiley',
  })
})

test('toRowValues fills the edit form, blank for a new row', () => {
  assert.deepEqual(toRowValues('authors', { name: 'A', bio: null }), {
    name: 'A',
    bio: '',
  })
  assert.deepEqual(toRowValues('publishers', undefined), { name: '' })
})

test('isNameConflict picks the duplicate-name codes', () => {
  assert.ok(isNameConflict('CATEGORY_EXISTS'))
  assert.ok(isNameConflict('PUBLISHER_EXISTS'))
  assert.ok(!isNameConflict('CATEGORY_IN_USE'))
  assert.ok(!isNameConflict(undefined))
})
