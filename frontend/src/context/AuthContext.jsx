import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
} from 'react'
import * as authApi from '../api/auth.js'
import { onUnauthorized, setAuthToken } from '../api/client.js'
import { readStoredAuth, writeStoredAuth } from './authStorage.js'

const AuthContext = createContext(null)

const noStorage = {
  getItem: () => null,
  setItem: () => {},
  removeItem: () => {},
}

const getStorage = () => {
  try {
    return window.localStorage
  } catch {
    return noStorage
  }
}

function initialState() {
  const stored = readStoredAuth(getStorage())
  if (!stored) return { token: null, user: null, status: 'guest' }
  setAuthToken(stored.token)
  return { token: stored.token, user: stored.user, status: 'loading' }
}

export function AuthProvider({ children }) {
  const [state, setState] = useState(initialState)

  // `from`: the page the user signed out on. That page sends them to /;
  // other protected pages (and an expired session, a 401) go to
  // /login?redirect=… as usual.
  const logout = useCallback(({ from = null } = {}) => {
    setAuthToken(null)
    writeStoredAuth(getStorage(), null)
    setState({ token: null, user: null, status: 'guest', signedOutFrom: from })
  }, [])

  useEffect(() => {
    onUnauthorized(() => logout())
    return () => onUnauthorized(null)
  }, [logout])

  const login = useCallback(async (email, password) => {
    const res = await authApi.login({ email, password })
    setAuthToken(res.accessToken)
    writeStoredAuth(getStorage(), { token: res.accessToken, user: res.user })
    setState({
      token: res.accessToken,
      user: res.user,
      status: 'authenticated',
    })
    return res.user
  }, [])

  const refreshMe = useCallback(async () => {
    try {
      const user = await authApi.getMe()
      setState((s) => {
        if (!s.token) return s
        writeStoredAuth(getStorage(), { token: s.token, user })
        return { ...s, user, status: 'authenticated' }
      })
      return user
    } catch (err) {
      if (err?.response?.status === 401) logout()
      else setState((s) => (s.token ? { ...s, status: 'authenticated' } : s))
      return null
    }
  }, [logout])

  useEffect(() => {
    // validate a stored token once on mount; state is set after the await
    // eslint-disable-next-line react-hooks/set-state-in-effect
    if (state.status === 'loading') refreshMe()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  const value = useMemo(
    () => ({
      user: state.user,
      role: state.user?.role ?? null,
      status: state.status,
      signedOutFrom: state.signedOutFrom ?? null,
      login,
      logout,
      refreshMe,
    }),
    [state, login, logout, refreshMe],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

// eslint-disable-next-line react-refresh/only-export-components
export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider')
  return ctx
}
