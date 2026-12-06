import { http, HttpResponse } from 'msw'
import { db } from '../db.js'
import { api, handle } from '../http.js'
import { requireRole } from '../services/auth.js'
import {
  activeMembers,
  circulation,
  dashboard,
  overdue,
  topBooks,
} from '../services/reports.js'

// F10: read-only. Librarians get the dashboard and the overdue list; the
// other reports are Admin only.
const STAFF = ['LIBRARIAN']
const ADMIN = ['ADMIN']

const report = (path, roles, build) =>
  http.get(
    api(path),
    handle(({ request }) => {
      requireRole(db, request, roles)
      return HttpResponse.json(build(db, new URL(request.url).searchParams))
    }),
  )

export const reportHandlers = [
  report('/reports/dashboard', STAFF, dashboard),
  report('/reports/overdue', STAFF, overdue),
  report('/reports/circulation', ADMIN, circulation),
  report('/reports/top-books', ADMIN, topBooks),
  report('/reports/active-members', ADMIN, activeMembers),
]
