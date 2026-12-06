import { lazy, Suspense } from 'react'
import { Navigate, useLocation } from 'react-router'
import { Spin } from 'antd'
import { useAuth } from '../context/AuthContext.jsx'
import { canAccess, forcedPasswordChangePath } from './access.js'

// Lazy: antd Result and its illustration stay out of the first load.
const ForbiddenPage = lazy(() => import('../pages/ForbiddenPage.jsx'))

export default function ProtectedRoute({ roles = [], children }) {
  const { user, role, status, signedOutFrom } = useAuth()
  const location = useLocation()

  if (status === 'loading') {
    return (
      <div
        style={{ display: 'grid', placeItems: 'center', minHeight: '100vh' }}
      >
        <Spin size="large" />
      </div>
    )
  }
  if (status === 'guest') {
    // Signing out here: go home, not to the login page (spec §6.2).
    if (signedOutFrom === location.pathname) return <Navigate to="/" replace />
    const redirect = encodeURIComponent(location.pathname + location.search)
    return <Navigate to={`/login?redirect=${redirect}`} replace />
  }
  const forced = forcedPasswordChangePath(user, location.pathname)
  if (forced) return <Navigate to={forced} replace />
  if (!canAccess(role, roles))
    return (
      <Suspense fallback={null}>
        <ForbiddenPage />
      </Suspense>
    )
  return children
}
