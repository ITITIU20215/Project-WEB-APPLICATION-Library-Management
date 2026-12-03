import { MockError } from '../errors.js'
import { nowIso } from '../clock.js'

export const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
export const PASSWORD_RE = /^(?=.*[A-Za-z])(?=.*\d).{8,72}$/
const PHONE_RE = /^[0-9+ ]{8,20}$/

export function toUserResponse(user) {
  // eslint-disable-next-line no-unused-vars
  const { password, passwordHash, ...rest } = user
  return rest
}

export const invalid = (fieldErrors) =>
  new MockError(400, 'Validation failed', { fieldErrors })

export const fullNameError = (fullName) =>
  !fullName || !String(fullName).trim() || String(fullName).length > 150
    ? { field: 'fullName', message: 'must not be blank (max 150)' }
    : null

export const phoneError = (phone) =>
  phone && !PHONE_RE.test(phone)
    ? { field: 'phone', message: 'must match ^[0-9+ ]{8,20}$' }
    : null

export function login(db, { email, password } = {}) {
  const fieldErrors = []
  if (!email) fieldErrors.push({ field: 'email', message: 'must not be blank' })
  if (!password)
    fieldErrors.push({ field: 'password', message: 'must not be blank' })
  if (fieldErrors.length) throw invalid(fieldErrors)

  const user = db.users.find(
    (u) => u.email === String(email).trim().toLowerCase(),
  )
  if (!user || user.password !== password) {
    throw new MockError(401, 'Invalid email or password', {
      code: 'INVALID_CREDENTIALS',
    })
  }
  if (user.status === 'DEACTIVATED') throw deactivated()
  return {
    accessToken: `mock.${user.id}`,
    tokenType: 'Bearer',
    expiresIn: 3600,
    user: toUserResponse(user),
  }
}

export function register(db, { email, password, fullName, phone } = {}) {
  const fieldErrors = []
  const mail = String(email ?? '')
    .trim()
    .toLowerCase()
  if (!mail || !EMAIL_RE.test(mail) || mail.length > 255)
    fieldErrors.push({
      field: 'email',
      message: 'must be a well-formed email address',
    })
  if (!password || !PASSWORD_RE.test(password))
    fieldErrors.push({
      field: 'password',
      message: 'must be 8-72 characters with a letter and a digit',
    })
  const nameErr = fullNameError(fullName)
  if (nameErr) fieldErrors.push(nameErr)
  const phoneErr = phoneError(phone)
  if (phoneErr) fieldErrors.push(phoneErr)
  if (fieldErrors.length) throw invalid(fieldErrors)

  if (db.users.some((u) => u.email === mail)) {
    throw new MockError(409, 'Email already registered', {
      code: 'EMAIL_EXISTS',
    })
  }
  const user = {
    id: db.users.reduce((m, u) => Math.max(m, u.id), 0) + 1,
    email: mail,
    fullName: String(fullName).trim(),
    phone: phone || null,
    role: 'MEMBER',
    status: 'ACTIVE',
    mustChangePassword: false,
    createdAt: nowIso(),
    password,
  }
  db.users.push(user)
  return toUserResponse(user)
}

export function userFromToken(db, token) {
  const match = /^mock\.(\d+)$/.exec(token ?? '')
  if (!match) return null
  return db.users.find((u) => u.id === Number(match[1])) ?? null
}

function bearer(request) {
  const header = request.headers.get('Authorization') ?? ''
  return header.startsWith('Bearer ') ? header.slice(7) : null
}

const deactivated = () =>
  new MockError(403, 'Account is deactivated', { code: 'ACCOUNT_DEACTIVATED' })

// BR-7: while mustChangePassword is set, only these two calls are allowed.
function allowedBeforePasswordChange(request) {
  const path = new URL(request.url).pathname
  return (
    (request.method === 'GET' && path.endsWith('/api/v1/auth/me')) ||
    (request.method === 'PUT' && path.endsWith('/api/v1/auth/me/password'))
  )
}

// Same checks, codes and order as the backend's JwtAuthenticationFilter.
export function requireUser(db, request) {
  const token = bearer(request)
  if (!token)
    throw new MockError(401, 'Authentication required', {
      code: 'UNAUTHORIZED',
    })
  const user = userFromToken(db, token)
  if (!user)
    throw new MockError(401, 'Invalid or expired token', {
      code: 'INVALID_TOKEN',
    })
  if (user.status === 'DEACTIVATED') throw deactivated()
  if (user.mustChangePassword && !allowedBeforePasswordChange(request))
    throw new MockError(403, 'Password change required', {
      code: 'PASSWORD_CHANGE_REQUIRED',
    })
  return user
}

export function requireRole(db, request, roles) {
  const user = requireUser(db, request)
  const allowed = user.role === 'ADMIN' || roles.includes(user.role)
  if (!allowed) throw new MockError(403, 'Access denied')
  return user
}

export function updateMe(db, user, { fullName, phone } = {}) {
  const fieldErrors = [fullNameError(fullName), phoneError(phone)].filter(
    Boolean,
  )
  if (fieldErrors.length) throw invalid(fieldErrors)
  user.fullName = String(fullName).trim()
  user.phone = phone || null
  return toUserResponse(user)
}

export function changePassword(
  db,
  user,
  { currentPassword, newPassword } = {},
) {
  // Validation (400) comes before the password check (403), as in the backend.
  if (!newPassword || !PASSWORD_RE.test(newPassword))
    throw invalid([
      {
        field: 'newPassword',
        message: 'must be 8-72 characters with a letter and a digit',
      },
    ])
  if (user.password !== currentPassword)
    throw new MockError(403, 'Current password is incorrect', {
      code: 'WRONG_PASSWORD',
    })
  user.password = newPassword
  user.mustChangePassword = false
}
