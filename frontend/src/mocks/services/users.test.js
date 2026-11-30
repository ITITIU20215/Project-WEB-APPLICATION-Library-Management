import test from 'node:test'
import assert from 'node:assert/strict'
import { createSeed } from '../seed.js'
import { listUsers, requireVisibleUser, toUserDetail } from './users.js'

const params = (qs) => new URLSearchParams(qs)
const byEmail = (db, email) => db.users.find((u) => u.email === email)

test('q matches name, email or phone without accents or case', () => {
  const db = createSeed()
  const admin = byEmail(db, 'admin@demo.local')
  const page = listUsers(db, params('q=tran minh'), admin)
  assert.ok(page.content.some((u) => u.email === 'member@demo.local'))
  const byMail = listUsers(db, params('q=BLOCKED@'), admin)
  assert.deepEqual(
    byMail.content.map((u) => u.email),
    ['blocked@demo.local'],
  )
})

test('results are sorted by fullName and carry no password', () => {
  const db = createSeed()
  const admin = byEmail(db, 'admin@demo.local')
  const { content } = listUsers(db, params('size=100'), admin)
  const names = content.map((u) => u.fullName)
  assert.deepEqual(
    names,
    [...names].sort((a, b) => a.localeCompare(b)),
  )
  assert.ok(content.every((u) => !('password' in u)))
})

test('a librarian only sees members, whatever role is asked for', () => {
  const db = createSeed()
  const librarian = byEmail(db, 'librarian@demo.local')
  const { content } = listUsers(db, params('role=ADMIN&size=100'), librarian)
  assert.ok(content.length > 0)
  assert.ok(content.every((u) => u.role === 'MEMBER'))
  assert.throws(
    () => requireVisibleUser(db, byEmail(db, 'admin@demo.local').id, librarian),
    (e) => e.status === 403,
  )
  assert.throws(
    () => requireVisibleUser(db, 9999, librarian),
    (e) => e.status === 404,
  )
})

test('an admin can filter by role and status', () => {
  const db = createSeed()
  const admin = byEmail(db, 'admin@demo.local')
  const staff = listUsers(db, params('role=LIBRARIAN'), admin)
  assert.equal(staff.totalElements, 2)
  const inactive = listUsers(db, params('status=DEACTIVATED'), admin)
  assert.equal(inactive.totalElements, 0)
})

test('UserDetailResponse adds loan, hold and fine counts', () => {
  const db = createSeed()
  const detail = toUserDetail(db, byEmail(db, 'member@demo.local'))
  assert.equal(detail.activeLoanCount, 3)
  assert.equal(detail.pendingReservationCount, 1)
  assert.equal(detail.outstandingFines, 20000)
  assert.equal('password' in detail, false)
})
