import { http, HttpResponse } from 'msw'
import { db } from '../db.js'
import { MockError } from '../errors.js'
import { api, handle } from '../http.js'
import { requireRole, requireUser } from '../services/auth.js'
import { requireBook } from '../services/catalog.js'
import {
  cancelHold,
  isOpen,
  listReservations,
  pageOf,
  placeHold,
  toReservationResponse,
} from '../services/reservations.js'

const STAFF = ['LIBRARIAN']

function holdOwner(user, memberId) {
  if (user.role === 'MEMBER') return user.id
  const id = Number(memberId)
  if (!Number.isInteger(id) || id <= 0) {
    throw new MockError(400, 'Validation failed', {
      code: 'validation',
      fieldErrors: [{ field: 'memberId', message: 'must not be null' }],
    })
  }
  return id
}

export const reservationHandlers = [
  http.post(
    api('/reservations'),
    handle(async ({ request }) => {
      const user = requireUser(db, request)
      const { bookId, memberId } = await request.json()
      const hold = placeHold(db, {
        bookId,
        memberId: holdOwner(user, memberId),
      })
      return HttpResponse.json(toReservationResponse(db, hold), { status: 201 })
    }),
  ),
  http.get(
    api('/me/reservations'),
    handle(({ request }) => {
      const user = requireRole(db, request, ['MEMBER'])
      const url = new URL(request.url)
      return HttpResponse.json(
        listReservations(db, url.searchParams, { memberId: user.id }),
      )
    }),
  ),
  http.delete(
    api('/reservations/:id'),
    handle(({ request, params }) => {
      const user = requireUser(db, request)
      cancelHold(db, { id: params.id, user })
      return new HttpResponse(null, { status: 204 })
    }),
  ),
  http.get(
    api('/reservations'),
    handle(({ request }) => {
      requireRole(db, request, STAFF)
      const url = new URL(request.url)
      return HttpResponse.json(
        pageOf(listReservations(db, url.searchParams), url.searchParams),
      )
    }),
  ),
  http.get(
    api('/books/:bookId/reservations'),
    handle(({ request, params }) => {
      requireRole(db, request, STAFF)
      const book = requireBook(db, params.bookId)
      const open = db.reservations
        .filter((r) => r.bookId === book.id && isOpen(r))
        .sort((a, b) => a.createdAt.localeCompare(b.createdAt) || a.id - b.id)
      return HttpResponse.json(open.map((r) => toReservationResponse(db, r)))
    }),
  ),
]
