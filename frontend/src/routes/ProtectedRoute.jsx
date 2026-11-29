import { Navigate, useLocation } from 'react-router'
import { Result, Spin } from 'antd'
import { useTranslation } from 'react-i18next'
import { useAuth } from '../context/AuthContext.jsx'
import { canAccess } from './access.js'

export default function ProtectedRoute({ roles = [], children }) {
  const { role, status } = useAuth()
  const location = useLocation()
  const { t } = useTranslation('errors')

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
    const redirect = encodeURIComponent(location.pathname + location.search)
    return <Navigate to={`/login?redirect=${redirect}`} replace />
  }
  if (!canAccess(role, roles)) {
    // Temporary placeholder; Task 7 swaps in ForbiddenPage.
    return <Result status="403" title="403" subTitle={t('forbidden')} />
  }
  return children
}
