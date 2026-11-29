import { http, HttpResponse } from 'msw'
import { db } from '../db.js'
import { MockError } from '../errors.js'
import { api, handle } from '../http.js'
import { paginate } from '../paging.js'
import { requireRole, requireUser } from '../services/auth.js'
import {
  checkout,
  listLoans,
  renew,
  requireLoan,
  returnCopy,
  toLoanResponse,
} from '../services/circulation.js'
import { toFineSummary } from '../services/fines.js'
import { toReservationResponse } from '../services/reservations.js'

const STAFF = ['LIBRARIAN']

const positiveId = (value) => {
  const id = Number(value)
  if (!Number.isInteger(id) || id <= 0) {
    throw new MockError(400, 'Validation failed', {
      code: 'validation',
      fieldErrors: [{ field: 'memberId', message: 'must be positive' }],
    })
  }
  return id
}

function page(rows, url) {
  const params = new URLSearchParams(url.searchParams)
  if (!params.get('sort')) params.set('sort', 'checkoutAt,desc')
  return paginate(rows, params)
}

export const circulationHandlers = [
  http.post(
    api('/loans'),
    handle(async ({ request }) => {
      const staff = requireRole(db, request, STAFF)
      const { memberId, barcode } = await request.json()
      const loan = checkout(db, {
        memberId: positiveId(memberId),
        barcode,
        staffId: staff.id,
      })
      return HttpResponse.json(toLoanResponse(db, loan), { status: 201 })
    }),
  ),
  http.post(
    api('/loans/return'),
    handle(async ({ request }) => {
      const staff = requireRole(db, request, STAFF)
      const { barcode } = await request.json()
      const { loan, fine, reservation } = returnCopy(db, {
        barcode,
        staffId: staff.id,
      })
      const copy = db.copies.find((c) => c.id === loan.copyId)
      return HttpResponse.json({
        loan: toLoanResponse(db, loan),
        fine: fine ? toFineSummary(fine) : null,
        reservation: reservation
          ? toReservationResponse(db, reservation)
          : null,
        copyStatus: copy.status,
      })
    }),
  ),
  http.post(
    api('/loans/:id/renew'),
    handle(({ request, params }) => {
      const user = requireUser(db, request)
      const loan = renew(db, { loanId: params.id, user })
      return HttpResponse.json(toLoanResponse(db, loan))
    }),
  ),
  http.get(
    api('/loans'),
    handle(({ request }) => {
      requireRole(db, request, STAFF)
      const url = new URL(request.url)
      return HttpResponse.json(page(listLoans(db, url.searchParams), url))
    }),
  ),
  http.get(
    api('/loans/:id'),
    handle(({ request, params }) => {
      const user = requireUser(db, request)
      const loan = requireLoan(db, params.id)
      if (user.role === 'MEMBER' && loan.memberId !== user.id) {
        throw new MockError(403, 'Not your loan', { code: 'NOT_OWNER' })
      }
      return HttpResponse.json(toLoanResponse(db, loan))
    }),
  ),
  http.get(
    api('/me/loans'),
    handle(({ request }) => {
      const user = requireRole(db, request, ['MEMBER'])
      const url = new URL(request.url)
      return HttpResponse.json(
        page(listLoans(db, url.searchParams, { memberId: user.id }), url),
      )
    }),
  ),
]
