import { MockError } from '../errors.js'
import { nowIso } from '../clock.js'
import { paginate } from '../paging.js'
import { nextIdIn } from './audit.js'

// The UI renders the text from `type` + `params`, so no message is stored.
export function notify(db, { userId, type, params = {} }) {
  const notification = {
    id: nextIdIn(db.notifications),
    userId,
    type,
    params,
    loanId: params.loanId ?? null,
    reservationId: params.reservationId ?? null,
    read: false,
    createdAt: nowIso(),
  }
  db.notifications.push(notification)
  return notification
}

export function toNotificationResponse(n) {
  return {
    id: n.id,
    type: n.type,
    params: n.params,
    loanId: n.loanId,
    reservationId: n.reservationId,
    read: n.read,
    createdAt: n.createdAt,
  }
}

const mine = (db, userId) => db.notifications.filter((n) => n.userId === userId)

export function listNotifications(db, userId, searchParams) {
  let list = mine(db, userId)
  if (searchParams.get('unreadOnly') === 'true')
    list = list.filter((n) => !n.read)
  list = [...list].sort(
    (a, b) => b.createdAt.localeCompare(a.createdAt) || b.id - a.id,
  )
  const noSort = new URLSearchParams(searchParams)
  noSort.delete('sort')
  const page = paginate(list, noSort)
  return { ...page, content: page.content.map(toNotificationResponse) }
}

export const unreadCount = (db, userId) =>
  mine(db, userId).filter((n) => !n.read).length

export function markRead(db, { id, user }) {
  const n = db.notifications.find((x) => x.id === Number(id))
  if (!n) {
    throw new MockError(404, 'Notification not found', {
      code: 'NOTIFICATION_NOT_FOUND',
      params: { id },
    })
  }
  if (n.userId !== user.id) {
    throw new MockError(403, 'Not your notification', { code: 'NOT_OWNER' })
  }
  n.read = true
  return toNotificationResponse(n)
}

export function markAllRead(db, userId) {
  for (const n of mine(db, userId)) n.read = true
}
