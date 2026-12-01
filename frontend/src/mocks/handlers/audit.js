import { http, HttpResponse } from 'msw'
import { db } from '../db.js'
import { api, handle } from '../http.js'
import { requireRole } from '../services/auth.js'
import { listAuditLogs } from '../services/audit.js'

// F13: read-only, Admin only.
export const auditHandlers = [
  http.get(
    api('/audit-logs'),
    handle(({ request }) => {
      requireRole(db, request, ['ADMIN'])
      return HttpResponse.json(
        listAuditLogs(db, new URL(request.url).searchParams),
      )
    }),
  ),
]
