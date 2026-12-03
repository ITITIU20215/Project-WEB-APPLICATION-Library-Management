import test from 'node:test'
import assert from 'node:assert/strict'
import {
  canAccess,
  forcedPasswordChangePath,
  isStaff,
  postLoginPath,
  safeRedirect,
  rolesFor,
} from './access.js'

test('canAccess', () => {
  assert.equal(canAccess('ADMIN', ['LIBRARIAN']), true)
  assert.equal(canAccess('MEMBER', ['LIBRARIAN', 'ADMIN']), false)
  assert.equal(canAccess(null, []), true)
  assert.equal(canAccess(null, ['MEMBER']), false)
  assert.equal(canAccess('LIBRARIAN', ['ADMIN']), false)
})

test('isStaff', () => {
  assert.equal(isStaff('LIBRARIAN'), true)
  assert.equal(isStaff('ADMIN'), true)
  assert.equal(isStaff('MEMBER'), false)
  assert.equal(isStaff(null), false)
})

test('rolesFor uses longest prefix', () => {
  assert.deepEqual(rolesFor('/staff/audit'), ['ADMIN'])
  assert.deepEqual(rolesFor('/staff/books'), ['LIBRARIAN'])
  assert.deepEqual(rolesFor('/search'), [])
  assert.deepEqual(rolesFor('/my/loans'), ['MEMBER'])
})

test('safeRedirect', () => {
  assert.equal(safeRedirect('/my/loans?tab=history'), '/my/loans?tab=history')
  assert.equal(safeRedirect('//evil.com'), null)
  assert.equal(safeRedirect('https://evil.com'), null)
  assert.equal(safeRedirect('/\\evil.com'), null)
  assert.equal(safeRedirect(null), null)
})

test('postLoginPath', () => {
  assert.equal(postLoginPath({ role: 'MEMBER' }, null), '/search')
  assert.equal(
    postLoginPath({ role: 'MEMBER' }, '/my/loans?tab=history'),
    '/my/loans?tab=history',
  )
  assert.equal(postLoginPath({ role: 'LIBRARIAN' }, null), '/staff')
  assert.equal(
    postLoginPath({ role: 'ADMIN', mustChangePassword: true }, '/staff'),
    '/account/password',
  )
  assert.equal(postLoginPath({ role: 'MEMBER' }, '//evil.com'), '/search')
  assert.equal(postLoginPath({ role: 'MEMBER' }, 'https://evil.com'), '/search')
  assert.equal(postLoginPath({ role: 'MEMBER' }, '/staff'), '/search')
  assert.equal(postLoginPath({ role: 'LIBRARIAN' }, '/staff/audit'), '/staff')
})

test('forcedPasswordChangePath', () => {
  const admin = { role: 'ADMIN', mustChangePassword: true }
  assert.equal(forcedPasswordChangePath(admin, '/staff'), '/account/password')
  assert.equal(forcedPasswordChangePath(admin, '/account'), '/account/password')
  assert.equal(forcedPasswordChangePath(admin, '/account/password'), null)
  assert.equal(forcedPasswordChangePath({ role: 'ADMIN' }, '/staff'), null)
  assert.equal(forcedPasswordChangePath(null, '/staff'), null)
})
