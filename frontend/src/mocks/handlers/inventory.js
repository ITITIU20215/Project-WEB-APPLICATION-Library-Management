import { http, HttpResponse } from 'msw'
import { db } from '../db.js'
import { api, handle } from '../http.js'
import { requireRole } from '../services/auth.js'
import {
  findCopyByBarcode,
  requireBook,
  toCopyResponse,
} from '../services/catalog.js'

const STAFF = ['LIBRARIAN']

export const inventoryHandlers = [
  http.get(
    api('/books/:bookId/copies'),
    handle(({ request, params }) => {
      requireRole(db, request, STAFF)
      const book = requireBook(db, params.bookId)
      return HttpResponse.json(
        db.copies
          .filter((c) => c.bookId === book.id)
          .map((c) => toCopyResponse(db, c)),
      )
    }),
  ),
  http.get(
    api('/copies/barcode/:barcode'),
    handle(({ request, params }) => {
      requireRole(db, request, STAFF)
      const barcode = decodeURIComponent(params.barcode)
      return HttpResponse.json(
        toCopyResponse(db, findCopyByBarcode(db, barcode)),
      )
    }),
  ),
]
