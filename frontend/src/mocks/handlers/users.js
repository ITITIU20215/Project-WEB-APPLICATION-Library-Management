import { http, HttpResponse } from 'msw'
import { db } from '../db.js'
import { api, handle } from '../http.js'
import { requireRole } from '../services/auth.js'
import {
  listUsers,
  requireVisibleUser,
  toUserDetail,
} from '../services/users.js'

const STAFF = ['LIBRARIAN']

// F02 read endpoints (the member search at the desk). Writes come in Task 14.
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
  http.get(
    api('/users/:id'),
    handle(({ request, params }) => {
      const viewer = requireRole(db, request, STAFF)
      return HttpResponse.json(
        toUserDetail(db, requireVisibleUser(db, params.id, viewer)),
      )
    }),
  ),
]
