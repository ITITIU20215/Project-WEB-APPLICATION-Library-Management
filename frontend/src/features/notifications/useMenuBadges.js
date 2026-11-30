import { useLocation } from 'react-router'
import { myLoans } from '../../api/circulation.js'
import { myReservations } from '../../api/reservations.js'
import { useAuth } from '../../context/AuthContext.jsx'
import { useApi } from '../../hooks/useApi.js'
import { menuBadges } from '../my/memberStats.js'

// Member sidebar badges, refreshed on every route change. Failures leave the
// badges empty rather than bothering the user.
export function useMenuBadges() {
  const { role } = useAuth()
  const { pathname } = useLocation()
  const isMember = role === 'MEMBER'
  const { data } = useApi(async () => {
    if (!isMember) return null
    const [active, ready] = await Promise.all([
      myLoans({ status: 'ACTIVE', size: 100 }),
      myReservations('READY'),
    ])
    return menuBadges(active, ready)
  }, [isMember, pathname])
  return (isMember && data) || {}
}
