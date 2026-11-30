import test from 'node:test'
import assert from 'node:assert/strict'
import { createSeed } from '../seed.js'
import { MockError } from '../errors.js'
import { login, userFromToken, requireRole, register } from './auth.js'

const req = (token) =>
  new Request('http://x/api/v1/y', {
    headers: token ? { Authorization: `Bearer ${token}` } : {},
  })

test('login returns a member token without password fields', () => {
  const db = createSeed()
  const r = login(db, { email: 'member@demo.local', password: 'demo1234' })
  assert.equal(r.user.role, 'MEMBER')
  assert.equal(r.tokenType, 'Bearer')
  assert.equal('passwordHash' in r.user, false)
  assert.equal('password' in r.user, false)
})

test('wrong password throws 401', () => {
  const db = createSeed()
  assert.throws(
    () => login(db, { email: 'member@demo.local', password: 'nope' }),
    (e) => e instanceof MockError && e.status === 401,
  )
})

test('unknown tokens resolve to null', () => {
  const db = createSeed()
  assert.equal(userFromToken(db, 'mock.999999'), null)
  assert.equal(userFromToken(db, 'garbage'), null)
})

test('requireRole lets ADMIN pass a LIBRARIAN check', () => {
  const db = createSeed()
  const { accessToken } = login(db, {
    email: 'admin@demo.local',
    password: 'demo1234',
  })
  assert.equal(requireRole(db, req(accessToken), ['LIBRARIAN']).role, 'ADMIN')
})

test('requireRole rejects MEMBER with 403', () => {
  const db = createSeed()
  const { accessToken } = login(db, {
    email: 'member@demo.local',
    password: 'demo1234',
  })
  assert.throws(
    () => requireRole(db, req(accessToken), ['LIBRARIAN']),
    (e) => e.status === 403,
  )
})

test('register rejects a duplicate email with EMAIL_EXISTS', () => {
  const db = createSeed()
  assert.throws(
    () =>
      register(db, {
        email: 'Member@Demo.local',
        password: 'abcd1234',
        fullName: 'X',
      }),
    (e) => e.status === 409 && e.code === 'EMAIL_EXISTS',
  )
})
