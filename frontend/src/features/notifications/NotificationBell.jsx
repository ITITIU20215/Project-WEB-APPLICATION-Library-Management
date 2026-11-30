import { useCallback, useEffect, useState } from 'react'
import { App, Badge, Button, Dropdown, Skeleton } from 'antd'
import { BellOutlined } from '@ant-design/icons'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import {
  listNotifications,
  markAllRead,
  markRead,
  unreadCount,
} from '../../api/notifications.js'
import DateText from '../../components/DateText.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import { useLanguage } from '../../i18n/useLanguage.js'
import { formatDate } from '../../utils/format.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'
import { notificationLink, notificationMessage } from './notificationView.js'
import './notifications.css'

const POLL_MS = 60_000
const LATEST = 10

// F11: unread badge polled every 60 s (paused while the tab is hidden) and a
// dropdown with the latest 10.
export default function NotificationBell() {
  const { t } = useTranslation('notifications')
  const { lang } = useLanguage()
  const { message } = App.useApp()
  const errorMessage = useErrorMessage()
  const navigate = useNavigate()
  const [count, setCount] = useState(0)
  const [open, setOpen] = useState(false)
  const [items, setItems] = useState(null)
  const [busy, setBusy] = useState(false)

  const refreshCount = useCallback(() => {
    if (document.hidden) return
    unreadCount()
      .then((r) => setCount(r.count ?? 0))
      .catch(() => {})
  }, [])

  useEffect(() => {
    refreshCount()
    const timer = setInterval(refreshCount, POLL_MS)
    document.addEventListener('visibilitychange', refreshCount)
    return () => {
      clearInterval(timer)
      document.removeEventListener('visibilitychange', refreshCount)
    }
  }, [refreshCount])

  const loadList = () =>
    listNotifications({ size: LATEST })
      .then((page) => setItems(page.content ?? []))
      .catch((err) => {
        setItems([])
        message.error(errorMessage(err))
      })

  const onOpenChange = (next) => {
    setOpen(next)
    if (next) {
      setItems(null)
      loadList()
      refreshCount()
    }
  }

  const onItem = (n) => {
    setOpen(false)
    if (!n.read) {
      setCount((c) => Math.max(0, c - 1))
      markRead(n.id).catch(() => refreshCount())
    }
    const link = notificationLink(n)
    if (link) navigate(link)
  }

  const onMarkAll = async () => {
    setBusy(true)
    try {
      await markAllRead()
      setCount(0)
      setItems((list) => list?.map((n) => ({ ...n, read: true })) ?? list)
    } catch (err) {
      message.error(errorMessage(err))
    } finally {
      setBusy(false)
    }
  }

  const panel = (
    <div className="notif-panel" role="dialog" aria-label={t('title')}>
      <div className="notif-panel__head">
        <span className="notif-panel__title">{t('title')}</span>
        <Button
          type="link"
          size="small"
          onClick={onMarkAll}
          loading={busy}
          disabled={count === 0 && !items?.some((n) => !n.read)}
        >
          {t('markAllRead')}
        </Button>
      </div>
      {items === null ? (
        <div style={{ padding: 12 }}>
          <Skeleton active title={false} paragraph={{ rows: 3 }} />
        </div>
      ) : items.length === 0 ? (
        <EmptyState message={t('empty')} />
      ) : (
        <ul className="notif-list">
          {items.map((n) => {
            const { key, params } = notificationMessage(n, (d) =>
              formatDate(d, lang),
            )
            return (
              <li key={n.id}>
                <button
                  type="button"
                  className={`notif-item${n.read ? '' : ' notif-item--unread'}`}
                  onClick={() => onItem(n)}
                >
                  {!n.read && (
                    <span className="notif-item__dot">
                      <span className="sr-only">{t('unread')}</span>
                    </span>
                  )}
                  <span className="notif-item__text">{t(key, params)}</span>
                  <span className="notif-item__time">
                    <DateText value={n.createdAt} withTime />
                  </span>
                </button>
              </li>
            )
          })}
        </ul>
      )}
    </div>
  )

  return (
    <Dropdown
      open={open}
      onOpenChange={onOpenChange}
      trigger={['click']}
      placement="bottomRight"
      popupRender={() => panel}
    >
      <Button
        type="text"
        shape="circle"
        aria-label={count ? t('bellUnread', { count }) : t('bell')}
        icon={
          <Badge count={count} size="small" offset={[2, -2]}>
            <BellOutlined style={{ fontSize: 18 }} />
          </Badge>
        }
      />
    </Dropdown>
  )
}
