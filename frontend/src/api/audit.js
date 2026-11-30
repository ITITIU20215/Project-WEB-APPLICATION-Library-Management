import client from './client.js'

export const listAuditLogs = (params) =>
  client.get('/audit-logs', { params }).then((r) => r.data)
