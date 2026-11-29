import { useState } from 'react'
import { App, Button } from 'antd'
import { CheckCircleOutlined, ClockCircleOutlined } from '@ant-design/icons'
import { useTranslation } from 'react-i18next'
import { Link, useLocation, useNavigate } from 'react-router'
import { myReservations, placeHold } from '../../api/reservations.js'
import { useAuth } from '../../context/AuthContext.jsx'
import { useApi } from '../../hooks/useApi.js'
import { useLanguage } from '../../i18n/useLanguage.js'
import { isStaff } from '../../routes/access.js'
import { formatDate } from '../../utils/format.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'
import './books.css'

const OPEN = ['PENDING', 'READY']

// F07: members hold a book with no copy available. Guests go to login first.
// Shows the member's open hold instead of the button once there is one.
export default function HoldButton({ book, onPlaced }) {
  const { t } = useTranslation('books')
  const { lang } = useLanguage()
  const { role } = useAuth()
  const { message } = App.useApp()
  const errorMessage = useErrorMessage()
  const navigate = useNavigate()
  const { pathname } = useLocation()
  const [placing, setPlacing] = useState(false)
  const isMember = role === 'MEMBER'

  const holds = useApi(
    () => (isMember ? myReservations() : Promise.resolve([])),
    [isMember, book.id],
  )

  if (isStaff(role)) return null

  const mine = holds.data?.find(
    (r) => r.book?.id === book.id && OPEN.includes(r.status),
  )
  if (mine) {
    const ready = mine.status === 'READY'
    return (
      <Link
        to="/my/reservations"
        className={`hold-status${ready ? ' hold-status--ready' : ''}`}
      >
        <CheckCircleOutlined aria-hidden="true" />
        {ready
          ? t('hold.ready', { date: formatDate(mine.expiresAt, lang) })
          : t('hold.position', { position: mine.queuePosition })}
      </Link>
    )
  }

  if (book.availableCopies > 0 || !book.totalCopies) return null

  const onClick = async () => {
    if (!role) {
      navigate(`/login?redirect=${encodeURIComponent(pathname)}`)
      return
    }
    setPlacing(true)
    try {
      await placeHold(book.id)
      message.success(t('hold.placed'))
      holds.reload()
      onPlaced?.()
    } catch (err) {
      message.error(errorMessage(err))
    } finally {
      setPlacing(false)
    }
  }

  return (
    <Button
      type="primary"
      icon={<ClockCircleOutlined />}
      loading={placing || (isMember && holds.loading && !holds.data)}
      onClick={onClick}
    >
      {t('hold.place')}
    </Button>
  )
}
