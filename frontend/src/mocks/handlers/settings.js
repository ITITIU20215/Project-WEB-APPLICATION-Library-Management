import { http, HttpResponse } from 'msw'
import { db } from '../db.js'
import { api, handle } from '../http.js'
import { requireRole } from '../services/auth.js'
import {
  getSettingResponse,
  listSettings,
  updateSetting,
} from '../services/settings.js'

export const settingsHandlers = [
  http.get(
    api('/settings'),
    handle(() => HttpResponse.json(listSettings(db))),
  ),
  http.get(
    api('/settings/:key'),
    handle(({ params }) =>
      HttpResponse.json(getSettingResponse(db, params.key)),
    ),
  ),
  http.put(
    api('/settings/:key'),
    handle(async ({ request, params }) => {
      const admin = requireRole(db, request, ['ADMIN'])
      const { value } = await request.json()
      return HttpResponse.json(updateSetting(db, params.key, value, admin))
    }),
  ),
]
