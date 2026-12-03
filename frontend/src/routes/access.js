export const ROLES = ['MEMBER', 'LIBRARIAN', 'ADMIN']

// Ordered [pathPrefix, roles[]]; the longest matching prefix wins. [] = public.
export const ROUTE_ROLES = [
  ['/staff/users/new', ['ADMIN']],
  ['/staff/settings', ['ADMIN']],
  ['/staff/audit', ['ADMIN']],
  ['/staff/reports/circulation', ['ADMIN']],
  ['/staff/reports/top-books', ['ADMIN']],
  ['/staff/reports/active-members', ['ADMIN']],
  ['/staff', ['LIBRARIAN']],
  ['/desk', ['LIBRARIAN']],
  ['/my', ['MEMBER']],
  ['/account', ['MEMBER', 'LIBRARIAN', 'ADMIN']],
]

const matches = (path, prefix) =>
  path === prefix || path.startsWith(prefix + '/')

export function rolesFor(path) {
  const pathname = String(path).split(/[?#]/)[0]
  let best = null
  for (const entry of ROUTE_ROLES) {
    if (
      matches(pathname, entry[0]) &&
      (!best || entry[0].length > best[0].length)
    ) {
      best = entry
    }
  }
  return best ? best[1] : []
}

export const isStaff = (role) => role === 'LIBRARIAN' || role === 'ADMIN'

export function canAccess(role, roles) {
  if (!roles || roles.length === 0) return true
  if (!role) return false
  if (roles.includes(role)) return true
  return role === 'ADMIN' && roles.includes('LIBRARIAN')
}

export function safeRedirect(redirect) {
  if (typeof redirect !== 'string') return null
  if (!redirect.startsWith('/') || redirect.startsWith('//')) return null
  if (redirect.includes('\\')) return null
  return redirect
}

export const CHANGE_PASSWORD_PATH = '/account/password'

// F01 BR-7: until the password is changed the backend answers 403 to almost
// everything, so signed-in pages send the user to the change-password page.
export function forcedPasswordChangePath(user, pathname) {
  return user?.mustChangePassword && pathname !== CHANGE_PASSWORD_PATH
    ? CHANGE_PASSWORD_PATH
    : null
}

export function postLoginPath(user, redirect) {
  if (user?.mustChangePassword) return CHANGE_PASSWORD_PATH
  const target = safeRedirect(redirect)
  if (target && canAccess(user?.role, rolesFor(target))) return target
  return isStaff(user?.role) ? '/staff' : '/search'
}
