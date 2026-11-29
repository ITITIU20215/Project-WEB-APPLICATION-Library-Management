import { http, HttpResponse } from 'msw'
import { db } from '../db.js'
import { nowIso } from '../clock.js'
import { api, handle } from '../http.js'
import { requireRole } from '../services/auth.js'
import { requireBook, toBookSummary } from '../services/catalog.js'

export const wishlistHandlers = [
  http.get(
    api('/me/wishlist'),
    handle(({ request }) => {
      const user = requireRole(db, request, ['MEMBER'])
      const items = db.wishlist
        .filter((w) => w.memberId === user.id)
        .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
      return HttpResponse.json(
        items.map((w) => toBookSummary(db, requireBook(db, w.bookId))),
      )
    }),
  ),
  http.put(
    api('/me/wishlist/:bookId'),
    handle(({ request, params }) => {
      const user = requireRole(db, request, ['MEMBER'])
      const book = requireBook(db, params.bookId)
      const exists = db.wishlist.some(
        (w) => w.memberId === user.id && w.bookId === book.id,
      )
      if (!exists) {
        db.wishlist.push({
          memberId: user.id,
          bookId: book.id,
          createdAt: nowIso(),
        })
      }
      return new HttpResponse(null, { status: 204 })
    }),
  ),
  http.delete(
    api('/me/wishlist/:bookId'),
    handle(({ request, params }) => {
      const user = requireRole(db, request, ['MEMBER'])
      const index = db.wishlist.findIndex(
        (w) => w.memberId === user.id && w.bookId === Number(params.bookId),
      )
      if (index >= 0) db.wishlist.splice(index, 1)
      return new HttpResponse(null, { status: 204 })
    }),
  ),
]
