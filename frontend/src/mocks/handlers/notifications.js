import { http, HttpResponse } from 'msw'
import { db } from '../db.js'
import { api, handle } from '../http.js'
import { requireUser } from '../services/auth.js'
import {
  listNotifications,
  markAllRead,
  markRead,
  unreadCount,
} from '../services/notifications.js'

export const notificationHandlers = [
  http.get(
    api('/me/notifications/unread-count'),
    handle(({ request }) => {
      const user = requireUser(db, request)
      return HttpResponse.json({ count: unreadCount(db, user.id) })
    }),
  ),
  http.get(
    api('/me/notifications'),
    handle(({ request }) => {
      const user = requireUser(db, request)
      return HttpResponse.json(
        listNotifications(db, user.id, new URL(request.url).searchParams),
      )
    }),
  ),
  http.patch(
    api('/notifications/:id/read'),
    handle(({ request, params }) => {
      const user = requireUser(db, request)
      return HttpResponse.json(markRead(db, { id: params.id, user }))
    }),
  ),
  http.post(
    api('/me/notifications/read-all'),
    handle(({ request }) => {
      const user = requireUser(db, request)
      markAllRead(db, user.id)
      return new HttpResponse(null, { status: 204 })
    }),
  ),
]
