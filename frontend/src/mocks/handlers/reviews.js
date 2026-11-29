import { http, HttpResponse } from 'msw'
import { db, nextId } from '../db.js'
import { nowIso } from '../clock.js'
import { MockError } from '../errors.js'
import { api, handle } from '../http.js'
import { requireRole, requireUser } from '../services/auth.js'
import {
  hasReturnedLoan,
  listReviews,
  requireBook,
  requireReview,
  toReviewResponse,
  validateReview,
} from '../services/catalog.js'

const forbidden = () =>
  new MockError(403, 'Access denied', { code: 'REVIEW_FORBIDDEN' })

export const reviewHandlers = [
  http.get(
    api('/books/:bookId/reviews'),
    handle(({ request, params }) =>
      HttpResponse.json(
        listReviews(db, params.bookId, new URL(request.url).searchParams),
      ),
    ),
  ),
  http.post(
    api('/books/:bookId/reviews'),
    handle(async ({ request, params }) => {
      const user = requireRole(db, request, ['MEMBER'])
      const book = requireBook(db, params.bookId)
      const body = await request.json()
      validateReview(body)
      if (!hasReturnedLoan(db, user.id, book.id)) {
        throw new MockError(
          403,
          'You can only review books you have borrowed',
          {
            code: 'REVIEW_NOT_BORROWED',
          },
        )
      }
      if (
        db.reviews.some((r) => r.bookId === book.id && r.memberId === user.id)
      ) {
        throw new MockError(409, 'You have already reviewed this book', {
          code: 'REVIEW_EXISTS',
        })
      }
      const review = {
        id: nextId('reviews'),
        bookId: book.id,
        memberId: user.id,
        rating: body.rating,
        comment: body.comment || null,
        createdAt: nowIso(),
        updatedAt: nowIso(),
      }
      db.reviews.push(review)
      return HttpResponse.json(toReviewResponse(db, review), { status: 201 })
    }),
  ),
  http.put(
    api('/reviews/:id'),
    handle(async ({ request, params }) => {
      const user = requireUser(db, request)
      const review = requireReview(db, params.id)
      if (review.memberId !== user.id) throw forbidden()
      const body = await request.json()
      validateReview(body)
      review.rating = body.rating
      review.comment = body.comment || null
      review.updatedAt = nowIso()
      return HttpResponse.json(toReviewResponse(db, review))
    }),
  ),
  http.delete(
    api('/reviews/:id'),
    handle(({ request, params }) => {
      const user = requireUser(db, request)
      const review = requireReview(db, params.id)
      if (review.memberId !== user.id && user.role === 'MEMBER') {
        throw forbidden()
      }
      db.reviews.splice(db.reviews.indexOf(review), 1)
      return new HttpResponse(null, { status: 204 })
    }),
  ),
]
