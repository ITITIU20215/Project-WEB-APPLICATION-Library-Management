export const AUTH_KEY = 'lib.auth'

export function readStoredAuth(storage) {
  try {
    const raw = storage.getItem(AUTH_KEY)
    if (!raw) return null
    const parsed = JSON.parse(raw)
    if (!parsed || typeof parsed.token !== 'string' || !parsed.token) {
      return null
    }
    return { token: parsed.token, user: parsed.user ?? null }
  } catch {
    return null
  }
}

export function writeStoredAuth(storage, auth) {
  try {
    if (auth) storage.setItem(AUTH_KEY, JSON.stringify(auth))
    else storage.removeItem(AUTH_KEY)
  } catch {
    // storage unavailable: carry on without persistence
  }
}
