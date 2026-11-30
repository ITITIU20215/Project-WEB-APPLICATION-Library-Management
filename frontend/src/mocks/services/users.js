import { MockError } from '../errors.js'
import { paginate } from '../paging.js'
import { toUserResponse } from './auth.js'
import { fold } from './catalog.js'
import { outstanding } from './fines.js'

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
