import test from 'node:test'
import assert from 'node:assert/strict'
import { menuFor } from './menu.js'

const paths = (groups) => groups.flatMap((g) => g.items.map((i) => i.path))
const group = (groups, key) => groups.find((g) => g.key === key)

test('guest sees only search and rules', () => {
  assert.deepEqual(paths(menuFor(null)), ['/search', '/rules'])
})

test('member has badges and no staff paths', () => {
  const groups = menuFor('MEMBER')
  assert.deepEqual(
    groups.map((g) => g.key),
    ['find', 'mine'],
  )
  const items = groups.flatMap((g) => g.items)
  assert.equal(items.find((i) => i.path === '/my/loans').badge, 'overdueLoans')
  assert.equal(
    items.find((i) => i.path === '/my/reservations').badge,
    'readyHolds',
  )
  assert.ok(!paths(groups).some((p) => p.startsWith('/staff')))
})

test('librarian groups, reports and exclusions', () => {
  const groups = menuFor('LIBRARIAN')
  assert.deepEqual(
    groups.map((g) => g.key),
    ['overview', 'desk', 'manage', 'reports'],
  )
  assert.deepEqual(
    group(groups, 'reports').items.map((i) => i.path),
    ['/staff/reports/overdue'],
  )
  assert.ok(!paths(groups).includes('/staff/audit'))
  assert.ok(!paths(groups).includes('/staff/settings'))
})

test('admin has 4 reports and a system group last', () => {
  const groups = menuFor('ADMIN')
  assert.equal(group(groups, 'reports').items.length, 4)
  assert.equal(groups.at(-1).key, 'system')
  assert.deepEqual(
    group(groups, 'system').items.map((i) => i.path),
    ['/staff/users/new', '/staff/settings', '/staff/audit'],
  )
})
