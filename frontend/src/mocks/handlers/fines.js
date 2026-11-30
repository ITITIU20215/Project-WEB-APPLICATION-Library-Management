import { http, HttpResponse } from 'msw'
import { db } from '../db.js'
import { MockError } from '../errors.js'
import { api, handle } from '../http.js'
import { paginate } from '../paging.js'
import { requireRole, requireUser } from '../services/auth.js'
import {
  memberFineSummary,
  recordPayment,
  requireFine,
  toFineResponse,
  toPaymentResponse,
  waiveFine,
} from '../services/fines.js'

const STAFF = ['LIBRARIAN']

const finesOf = (memberId, searchParams) => {
  const status = searchParams.get('status')
  const wanted = searchParams.get('memberId')
  return db.fines
    .filter(
      (f) =>
        (memberId == null || f.memberId === memberId) &&
        (!wanted || f.memberId === Number(wanted)) &&
        (!status || f.status === status),
    )
    .sort((a, b) => b.createdAt.localeCompare(a.createdAt) || b.id - a.id)
    .map((f) => toFineResponse(db, f, { withPayments: memberId != null }))
}

export const fineHandlers = [
  http.get(
    api('/me/fines'),
    handle(({ request }) => {
      const user = requireRole(db, request, ['MEMBER'])
      const { outstandingBalance, blocked } = memberFineSummary(db, user.id)
      return HttpResponse.json({
        outstandingBalance,
        blocked,
        fines: finesOf(user.id, new URL(request.url).searchParams),
      })
    }),
  ),
  http.get(
    api('/fines'),
    handle(({ request }) => {
      requireRole(db, request, STAFF)
      const params = new URL(request.url).searchParams
      const noSort = new URLSearchParams(params)
      noSort.delete('sort')
      return HttpResponse.json(paginate(finesOf(null, params), noSort))
    }),
  ),
  http.get(
    api('/fines/:id'),
    handle(({ request, params }) => {
      const user = requireUser(db, request)
      const fine = requireFine(db, params.id)
      if (user.role === 'MEMBER' && fine.memberId !== user.id) {
        throw new MockError(403, 'Not your fine', { code: 'NOT_OWNER' })
      }
      return HttpResponse.json(toFineResponse(db, fine, { withPayments: true }))
    }),
  ),
  http.post(
    api('/fines/:id/payments'),
    handle(async ({ request, params }) => {
      const staff = requireRole(db, request, STAFF)
      const { amount, method } = await request.json()
      const result = recordPayment(db, {
        fineId: params.id,
        amount,
        method,
        staffId: staff.id,
      })
      return HttpResponse.json(
        {
          ...toPaymentResponse(result.payment),
          fine: toFineResponse(db, result.fine, { withPayments: true }),
        },
        { status: 201 },
      )
    }),
  ),
  http.post(
    api('/fines/:id/waive'),
    handle(async ({ request, params }) => {
      const admin = requireRole(db, request, ['ADMIN'])
      const { reason } = await request.json()
      const fine = waiveFine(db, {
        fineId: params.id,
        reason,
        adminId: admin.id,
      })
      return HttpResponse.json(toFineResponse(db, fine, { withPayments: true }))
    }),
  ),
  http.get(
    api('/users/:id/fines/summary'),
    handle(({ request, params }) => {
      requireRole(db, request, STAFF)
      const member = db.users.find((u) => u.id === Number(params.id))
      if (!member) {
        throw new MockError(404, 'User not found', {
          code: 'USER_NOT_FOUND',
          params: { id: params.id },
        })
      }
      return HttpResponse.json(memberFineSummary(db, member.id))
    }),
  ),
]
