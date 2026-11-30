import { useState } from 'react'
import { App, Button } from 'antd'
import { HeartFilled, HeartOutlined } from '@ant-design/icons'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate } from 'react-router'
import {
  addToWishlist,
  listWishlist,
  removeFromWishlist,
} from '../../api/wishlist.js'
import { useAuth } from '../../context/AuthContext.jsx'
import { useApi } from '../../hooks/useApi.js'
import { isStaff } from '../../routes/access.js'
import { tokens } from '../../theme/tokens.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'

// F12 heart. Members toggle it; guests are sent to login; staff see nothing.
export default function WishlistToggle({ bookId }) {
  const { t } = useTranslation('books')
  const { role } = useAuth()
  const { message } = App.useApp()
  const errorMessage = useErrorMessage()
  const navigate = useNavigate()
  const { pathname } = useLocation()
  const isMember = role === 'MEMBER'
  const [saved, setSaved] = useState(null) // null = not toggled yet
  const [busy, setBusy] = useState(false)

  const list = useApi(
    () => (isMember ? listWishlist() : Promise.resolve([])),
    [isMember],
  )

  if (isStaff(role)) return null

  const inList = saved ?? list.data?.some((b) => b.id === bookId) ?? false

  const onClick = async () => {
    if (!role) {
      navigate(`/login?redirect=${encodeURIComponent(pathname)}`)
      return
    }
    setBusy(true)
    try {
      if (inList) await removeFromWishlist(bookId)
      else await addToWishlist(bookId)
      setSaved(!inList)
      message.success(t(inList ? 'wishlist.removed' : 'wishlist.added'))
    } catch (err) {
      message.error(errorMessage(err))
    } finally {
      setBusy(false)
    }
  }

  return (
    <Button
      icon={
        inList ? (
          <HeartFilled style={{ color: tokens.status.danger.fg }} />
        ) : (
          <HeartOutlined />
        )
      }
      aria-pressed={inList}
      title={t(inList ? 'wishlist.removeLabel' : 'wishlist.addLabel')}
      loading={busy || (isMember && list.loading && !list.data)}
      onClick={onClick}
    >
      {t('wishlist.add')}
    </Button>
  )
}
