import { http, HttpResponse } from 'msw'
import { db } from '../db.js'
import { api, handle } from '../http.js'
import { requireRole } from '../services/auth.js'
import {
  changeRole,
  changeStatus,
  createStaff,
  listUsers,
  requireVisibleUser,
  toUserDetail,
} from '../services/users.js'

const STAFF = ['LIBRARIAN']
const ADMIN = ['ADMIN']

// F02: member search and detail (staff), create staff (Admin), status.
export const userHandlers = [
  http.get(
    api('/users'),
    handle(({ request }) => {
      const viewer = requireRole(db, request, STAFF)
      return HttpResponse.json(
        listUsers(db, new URL(request.url).searchParams, viewer),
      )
    }),
  ),
  http.post(
    api('/users'),
    handle(async ({ request }) => {
      const admin = requireRole(db, request, ADMIN)
      const body = await request.json()
      return HttpResponse.json(createStaff(db, body, admin), { status: 201 })
    }),
  ),
  http.get(
    api('/users/:id'),
    handle(({ request, params }) => {
      const viewer = requireRole(db, request, STAFF)
      return HttpResponse.json(
        toUserDetail(db, requireVisibleUser(db, params.id, viewer)),
      )
    }),
  ),
  http.patch(
    api('/users/:id/role'),
    handle(async ({ request, params }) => {
      const admin = requireRole(db, request, ADMIN)
      const { role } = await request.json()
      return HttpResponse.json(changeRole(db, params.id, role, admin))
    }),
  ),
  http.patch(
    api('/users/:id/status'),
    handle(async ({ request, params }) => {
      const viewer = requireRole(db, request, STAFF)
      const { status } = await request.json()
      return HttpResponse.json(changeStatus(db, params.id, status, viewer))
    }),
  ),
]
