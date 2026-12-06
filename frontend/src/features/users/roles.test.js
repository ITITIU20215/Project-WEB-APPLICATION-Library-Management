import test from 'node:test'
import assert from 'node:assert/strict'
import { canChangeRole, isWarning, roleChangeNotes } from './roles.js'

const member = {
  id: 5,
  role: 'MEMBER',
  activeLoanCount: 0,
  pendingReservationCount: 0,
  outstandingFines: 0,
}

test('only an Admin changes roles, never their own', () => {
  assert.ok(canChangeRole('ADMIN', 1, member))
  assert.ok(!canChangeRole('ADMIN', 5, member))
  assert.ok(!canChangeRole('LIBRARIAN', 1, member))
  assert.ok(!canChangeRole('ADMIN', 1, null))
})

test('no notes until a different role is picked', () => {
  assert.deepEqual(roleChangeNotes(member, undefined), [])
  assert.deepEqual(roleChangeNotes(member, 'MEMBER'), [])
  assert.deepEqual(roleChangeNotes(null, 'ADMIN'), [])
})

test('notes for gaining and losing admin rights', () => {
  assert.deepEqual(roleChangeNotes(member, 'ADMIN'), ['toAdmin'])
  assert.deepEqual(roleChangeNotes({ ...member, role: 'ADMIN' }, 'LIBRARIAN'), [
    'fromAdmin',
  ])
  assert.deepEqual(roleChangeNotes({ ...member, role: 'ADMIN' }, 'MEMBER'), [
    'fromAdmin',
    'toMember',
  ])
  assert.deepEqual(
    roleChangeNotes({ ...member, role: 'LIBRARIAN' }, 'MEMBER'),
    ['toMember'],
  )
})

test('a member with loans, holds or fines keeps them after the change', () => {
  assert.deepEqual(
    roleChangeNotes({ ...member, activeLoanCount: 2 }, 'LIBRARIAN'),
    ['memberRecords'],
  )
  assert.deepEqual(
    roleChangeNotes({ ...member, outstandingFines: 5000 }, 'ADMIN'),
    ['toAdmin', 'memberRecords'],
  )
  assert.deepEqual(roleChangeNotes(member, 'LIBRARIAN'), [])
})

test('admin changes are warnings, the rest are info', () => {
  assert.ok(isWarning('toAdmin'))
  assert.ok(isWarning('fromAdmin'))
  assert.ok(!isWarning('toMember'))
  assert.ok(!isWarning('memberRecords'))
})
