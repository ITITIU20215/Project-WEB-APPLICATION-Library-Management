import { nowIso } from '../clock.js'
import { MockError } from '../errors.js'
import { paginate } from '../paging.js'
import { audit, nextIdIn } from './audit.js'
import {
  EMAIL_RE,
  PASSWORD_RE,
  fullNameError,
  invalid,
  phoneError,
  toUserResponse,
} from './auth.js'
import { fold } from './catalog.js'
import { outstanding } from './fines.js'

const STAFF_ROLES = ['LIBRARIAN', 'ADMIN']
const STATUSES = ['ACTIVE', 'DEACTIVATED']

// F02: a Librarian works with members only; an Admin sees everyone.
const isAdmin = (viewer) => viewer?.role === 'ADMIN'

// GET /users?q=&role=&status=&page=&size=&sort= (default sort fullName,asc).
export function listUsers(db, searchParams, viewer) {
  const needle = fold((searchParams.get('q') ?? '').trim())
  const role = isAdmin(viewer) ? searchParams.get('role') : 'MEMBER'
  const status = searchParams.get('status')
  const rows = db.users
    .filter(
      (u) =>
        (!role || u.role === role) &&
        (!status || u.status === status) &&
        (!needle ||
          [u.fullName, u.email, u.phone].some((v) => fold(v).includes(needle))),
    )
    .map(toUserResponse)
  const params = new URLSearchParams(searchParams)
  if (!params.get('sort')) params.set('sort', 'fullName,asc')
  return paginate(rows, params)
}

// GET /users/{id}: 404 when missing, 403 when a Librarian asks for staff.
export function requireVisibleUser(db, id, viewer) {
  const user = db.users.find((u) => u.id === Number(id))
  if (!user) {
    throw new MockError(404, 'User not found', {
      code: 'USER_NOT_FOUND',
      params: { id },
    })
  }
  if (!isAdmin(viewer) && user.role !== 'MEMBER') {
    throw new MockError(403, 'Access denied')
  }
  return user
}

// POST /users (Admin), F02 BR-1: staff only, must change the password.
export function createStaff(db, body = {}, admin) {
  const { fullName, phone, role, temporaryPassword } = body
  const email = String(body.email ?? '')
    .trim()
    .toLowerCase()
  const fieldErrors = [fullNameError(fullName), phoneError(phone)].filter(
    Boolean,
  )
  if (!EMAIL_RE.test(email) || email.length > 255)
    fieldErrors.push({
      field: 'email',
      message: 'must be a well-formed email address',
    })
  if (!temporaryPassword || !PASSWORD_RE.test(temporaryPassword))
    fieldErrors.push({
      field: 'temporaryPassword',
      message: 'must be 8-72 characters with a letter and a digit',
    })
  if (role === 'MEMBER') {
    throw new MockError(400, 'Members register themselves', {
      code: 'MEMBER_SELF_REGISTER',
    })
  }
  if (!STAFF_ROLES.includes(role))
    fieldErrors.push({ field: 'role', message: 'must be LIBRARIAN or ADMIN' })
  if (fieldErrors.length) throw invalid(fieldErrors)
  if (db.users.some((u) => u.email === email)) {
    throw new MockError(409, 'Email already registered', {
      code: 'EMAIL_EXISTS',
    })
  }

  const user = {
    id: nextIdIn(db.users),
    email,
    fullName: String(fullName).trim(),
    phone: phone || null,
    role,
    status: 'ACTIVE',
    mustChangePassword: true,
    createdAt: nowIso(),
    password: temporaryPassword,
  }
  db.users.push(user)
  audit(db, {
    actorId: admin.id,
    action: 'USER_CREATED',
    entityType: 'USER',
    entityId: user.id,
    details: { email, role },
  })
  return toUserResponse(user)
}

const activeAdmins = (db) =>
  db.users.filter((u) => u.role === 'ADMIN' && u.status === 'ACTIVE').length

// PATCH /users/{id}/status, F02 BR-2..BR-5.
export function changeStatus(db, id, status, viewer) {
  const user = requireVisibleUser(db, id, viewer)
  if (!STATUSES.includes(status)) {
    throw invalid([
      { field: 'status', message: 'must be ACTIVE or DEACTIVATED' },
    ])
  }
  if (user.id === viewer.id) {
    throw new MockError(403, 'You cannot change your own status', {
      code: 'SELF_CHANGE',
    })
  }
  if (user.status === status) return toUserResponse(user)
  if (
    status === 'DEACTIVATED' &&
    user.role === 'ADMIN' &&
    activeAdmins(db) <= 1
  ) {
    throw new MockError(409, 'The last active admin cannot be deactivated', {
      code: 'LAST_ADMIN',
    })
  }
  const from = user.status
  user.status = status
  audit(db, {
    actorId: viewer.id,
    action: 'USER_STATUS_CHANGED',
    entityType: 'USER',
    entityId: user.id,
    details: { from, to: status },
  })
  return toUserResponse(user)
}

const ROLES = ['MEMBER', 'LIBRARIAN', 'ADMIN']

// PATCH /users/{id}/role (Admin; the handler checks it), F02 BR-3, BR-4.
export function changeRole(db, id, role, viewer) {
  const user = requireVisibleUser(db, id, viewer)
  if (!ROLES.includes(role)) {
    throw new MockError(400, 'Validation failed', {
      code: 'validation',
      fieldErrors: [
        { field: 'role', message: 'must be MEMBER, LIBRARIAN or ADMIN' },
      ],
    })
  }
  if (user.id === viewer.id) {
    throw new MockError(403, 'You cannot change your own role', {
      code: 'SELF_CHANGE',
    })
  }
  if (user.role === role) return toUserResponse(user)
  if (
    user.role === 'ADMIN' &&
    user.status === 'ACTIVE' &&
    activeAdmins(db) <= 1
  ) {
    throw new MockError(409, 'The last active admin cannot be demoted', {
      code: 'LAST_ADMIN',
    })
  }
  const from = user.role
  user.role = role
  audit(db, {
    actorId: viewer.id,
    action: 'USER_ROLE_CHANGED',
    entityType: 'USER',
    entityId: user.id,
    details: { from, to: role },
  })
  return toUserResponse(user)
}

// UserDetailResponse = UserResponse + activeLoanCount, pendingReservationCount, outstandingFines.
export function toUserDetail(db, user) {
  return {
    ...toUserResponse(user),
    activeLoanCount: db.loans.filter(
      (l) => l.memberId === user.id && l.status === 'ACTIVE',
    ).length,
    pendingReservationCount: db.reservations.filter(
      (r) => r.memberId === user.id && r.status === 'PENDING',
    ).length,
    outstandingFines: outstanding(db, user.id),
  }
}
