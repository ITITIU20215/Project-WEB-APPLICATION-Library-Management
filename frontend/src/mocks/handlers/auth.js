import { http, HttpResponse } from 'msw'
import { db } from '../db.js'
import { api, handle } from '../http.js'
import {
  login,
  register,
  requireUser,
  toUserResponse,
  updateMe,
  changePassword,
} from '../services/auth.js'

export const authHandlers = [
  http.post(
    api('/auth/register'),
    handle(async ({ request }) =>
      HttpResponse.json(register(db, await request.json()), { status: 201 }),
    ),
  ),
  http.post(
    api('/auth/login'),
    handle(async ({ request }) =>
      HttpResponse.json(login(db, await request.json())),
    ),
  ),
  http.get(
    api('/auth/me'),
    handle(({ request }) =>
      HttpResponse.json(toUserResponse(requireUser(db, request))),
    ),
  ),
  http.put(
    api('/auth/me'),
    handle(async ({ request }) => {
      const user = requireUser(db, request)
      return HttpResponse.json(updateMe(db, user, await request.json()))
    }),
  ),
  http.put(
    api('/auth/me/password'),
    handle(async ({ request }) => {
      const user = requireUser(db, request)
      changePassword(db, user, await request.json())
      return new HttpResponse(null, { status: 204 })
    }),
  ),
]
