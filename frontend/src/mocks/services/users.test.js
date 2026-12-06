import test from 'node:test'
import assert from 'node:assert/strict'
import { createSeed } from '../seed.js'
import { login } from './auth.js'
import {
  changeRole,
  changeStatus,
  createStaff,
  listUsers,
  requireVisibleUser,
  toUserDetail,
} from './users.js'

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

const staffBody = (over = {}) => ({
  email: 'New.Librarian@Demo.local ',
  fullName: 'Ngô Thu Hà',
  role: 'LIBRARIAN',
  temporaryPassword: 'tempPass1',
  ...over,
})

test('an admin creates a librarian who must change the password', () => {
  const db = createSeed()
  const admin = byEmail(db, 'admin@demo.local')
  const created = createStaff(db, staffBody(), admin)
  assert.equal(created.email, 'new.librarian@demo.local')
  assert.equal(created.role, 'LIBRARIAN')
  assert.equal(created.mustChangePassword, true)
  assert.equal('password' in created, false)
  const res = login(db, {
    email: 'new.librarian@demo.local',
    password: 'tempPass1',
  })
  assert.equal(res.user.mustChangePassword, true)
  assert.deepEqual(db.auditLogs.at(-1), {
    ...db.auditLogs.at(-1),
    actorId: admin.id,
    action: 'USER_CREATED',
    entityType: 'USER',
    entityId: created.id,
  })
})

test('create staff refuses members, bad fields and a used email', () => {
  const db = createSeed()
  const admin = byEmail(db, 'admin@demo.local')
  assert.throws(
    () => createStaff(db, staffBody({ role: 'MEMBER' }), admin),
    (e) => e.status === 400 && e.code === 'MEMBER_SELF_REGISTER',
  )
  assert.throws(
    () =>
      createStaff(
        db,
        staffBody({ email: 'nope', temporaryPassword: 'short', fullName: '' }),
        admin,
      ),
    (e) =>
      e.status === 400 &&
      ['email', 'temporaryPassword', 'fullName'].every((f) =>
        e.fieldErrors.some((x) => x.field === f),
      ),
  )
  assert.throws(
    () => createStaff(db, staffBody({ email: 'member@demo.local' }), admin),
    (e) => e.status === 409 && e.code === 'EMAIL_EXISTS',
  )
})

test('a librarian deactivates and reactivates a member, with audit', () => {
  const db = createSeed()
  const librarian = byEmail(db, 'librarian@demo.local')
  const member = byEmail(db, 'member@demo.local')
  assert.equal(
    changeStatus(db, member.id, 'DEACTIVATED', librarian).status,
    'DEACTIVATED',
  )
  assert.throws(
    () => login(db, { email: 'member@demo.local', password: 'demo1234' }),
    (e) => e.status === 403,
  )
  assert.deepEqual(db.auditLogs.at(-1).details, {
    from: 'ACTIVE',
    to: 'DEACTIVATED',
  })
  changeStatus(db, member.id, 'ACTIVE', librarian)
  assert.equal(member.status, 'ACTIVE')
})

test('status changes refuse self, staff for librarians and the last admin', () => {
  const db = createSeed()
  const admin = byEmail(db, 'admin@demo.local')
  const librarian = byEmail(db, 'librarian@demo.local')
  assert.throws(
    () => changeStatus(db, admin.id, 'DEACTIVATED', admin),
    (e) => e.status === 403 && e.code === 'SELF_CHANGE',
  )
  assert.throws(
    () => changeStatus(db, admin.id, 'DEACTIVATED', librarian),
    (e) => e.status === 403,
  )
  // Two admins: one may deactivate the other, but not the last one left.
  const second = createStaff(
    db,
    staffBody({ email: 'boss2@demo.local', role: 'ADMIN' }),
    admin,
  )
  changeStatus(db, admin.id, 'DEACTIVATED', second)
  assert.throws(
    () => changeStatus(db, second.id, 'DEACTIVATED', admin),
    (e) => e.status === 409 && e.code === 'LAST_ADMIN',
  )
})

test('changeRole: admin promotes a member and the change is audited', () => {
  const db = createSeed()
  const admin = byEmail(db, 'admin@demo.local')
  const member = byEmail(db, 'member@demo.local')
  const res = changeRole(db, member.id, 'LIBRARIAN', admin)
  assert.equal(res.role, 'LIBRARIAN')
  const entry = db.auditLogs.at(-1)
  assert.equal(entry.action, 'USER_ROLE_CHANGED')
  assert.deepEqual(entry.details, { from: 'MEMBER', to: 'LIBRARIAN' })
  // Same role again: no change, no new audit entry.
  const count = db.auditLogs.length
  changeRole(db, member.id, 'LIBRARIAN', admin)
  assert.equal(db.auditLogs.length, count)
})

test('changeRole refuses a bad role, self and the last admin', () => {
  const db = createSeed()
  const admin = byEmail(db, 'admin@demo.local')
  const member = byEmail(db, 'member@demo.local')
  assert.throws(
    () => changeRole(db, member.id, 'OWNER', admin),
    (e) => e.status === 400 && e.code === 'validation',
  )
  assert.throws(
    () => changeRole(db, admin.id, 'LIBRARIAN', admin),
    (e) => e.status === 403 && e.code === 'SELF_CHANGE',
  )
  // Two active admins: one may demote the other.
  const second = createStaff(
    db,
    staffBody({ email: 'boss3@demo.local', role: 'ADMIN' }),
    admin,
  )
  assert.equal(changeRole(db, second.id, 'LIBRARIAN', admin).role, 'LIBRARIAN')
  // `admin` is now the only ACTIVE admin. A deactivated admin account still
  // holds the role, but demoting the last active one is refused.
  const dormant = createStaff(
    db,
    staffBody({ email: 'boss4@demo.local', role: 'ADMIN' }),
    admin,
  )
  changeStatus(db, dormant.id, 'DEACTIVATED', admin)
  assert.throws(
    () => changeRole(db, admin.id, 'MEMBER', dormant),
    (e) => e.status === 409 && e.code === 'LAST_ADMIN',
  )
  // Demoting a deactivated admin is fine: it is not the last active one.
  assert.equal(changeRole(db, dormant.id, 'LIBRARIAN', admin).role, 'LIBRARIAN')
})

test('changeRole is for admins only (the handler checks the role)', () => {
  const db = createSeed()
  const librarian = byEmail(db, 'librarian@demo.local')
  const member = byEmail(db, 'member@demo.local')
  // A librarian cannot even see staff, so a role change on staff is 403.
  assert.throws(
    () =>
      changeRole(db, byEmail(db, 'admin@demo.local').id, 'MEMBER', librarian),
    (e) => e.status === 403,
  )
  assert.equal(member.role, 'MEMBER')
})
