import { http, HttpResponse } from 'msw'
import { db } from '../db.js'
import { api, handle } from '../http.js'
import { requireRole } from '../services/auth.js'
import {
  findCopyByBarcode,
  requireBook,
  toCopyResponse,
} from '../services/catalog.js'
import {
  addCopies,
  changeCopyStatus,
  deleteCopy,
  updateCopy,
} from '../services/inventory.js'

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
  http.post(
    api('/books/:bookId/copies'),
    handle(async ({ request, params }) => {
      requireRole(db, request, STAFF)
      return HttpResponse.json(
        addCopies(db, params.bookId, await request.json()),
        { status: 201 },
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
  http.put(
    api('/copies/:id'),
    handle(async ({ request, params }) => {
      requireRole(db, request, STAFF)
      return HttpResponse.json(updateCopy(db, params.id, await request.json()))
    }),
  ),
  http.patch(
    api('/copies/:id/status'),
    handle(async ({ request, params }) => {
      const staff = requireRole(db, request, STAFF)
      const { status } = await request.json()
      return HttpResponse.json(changeCopyStatus(db, params.id, status, staff))
    }),
  ),
  http.delete(
    api('/copies/:id'),
    handle(({ request, params }) => {
      requireRole(db, request, STAFF)
      deleteCopy(db, params.id)
      return new HttpResponse(null, { status: 204 })
    }),
  ),
]
