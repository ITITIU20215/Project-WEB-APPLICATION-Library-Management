import client from './client.js'

const data = (r) => r.data

export const listNotifications = (params) =>
  client.get('/me/notifications', { params }).then(data)
export const unreadCount = () =>
  client.get('/me/notifications/unread-count').then(data)
export const markRead = (id) =>
  client.patch(`/notifications/${id}/read`).then(data)
export const markAllRead = () =>
  client.post('/me/notifications/read-all').then(data)
