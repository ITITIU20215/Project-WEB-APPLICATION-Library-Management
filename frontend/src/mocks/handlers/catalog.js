import { http, HttpResponse } from 'msw'
import { db } from '../db.js'
import { api, handle } from '../http.js'
import { paginate } from '../paging.js'
import { requireRole } from '../services/auth.js'
import {
  createAuthor,
  createBook,
  createCategory,
  createPublisher,
  deleteAuthor,
  deleteBook,
  deleteCategory,
  deletePublisher,
  listAuthors,
  listCategories,
  listPublishers,
  requireBook,
  toBookDetail,
  toBookSummary,
  updateAuthor,
  updateBook,
  updateCategory,
  updatePublisher,
} from '../services/catalog.js'

const STAFF = ['LIBRARIAN']
const query = (request) => new URL(request.url).searchParams
const noContent = () => new HttpResponse(null, { status: 204 })

// POST, PUT and DELETE for one of authors / categories / publishers (staff).
function writeHandlers(path, create, update, remove) {
  return [
    http.post(
      api(path),
      handle(async ({ request }) => {
        requireRole(db, request, STAFF)
        return HttpResponse.json(create(db, await request.json()), {
          status: 201,
        })
      }),
    ),
    http.put(
      api(`${path}/:id`),
      handle(async ({ request, params }) => {
        requireRole(db, request, STAFF)
        return HttpResponse.json(update(db, params.id, await request.json()))
      }),
    ),
    http.delete(
      api(`${path}/:id`),
      handle(({ request, params }) => {
        requireRole(db, request, STAFF)
        remove(db, params.id)
        return noContent()
      }),
    ),
  ]
}

export const catalogHandlers = [
  http.get(
    api('/books'),
    handle(({ request }) =>
      HttpResponse.json(
        paginate(
          db.books.map((b) => toBookSummary(db, b)),
          query(request),
        ),
      ),
    ),
  ),
  http.get(
    api('/books/:id'),
    handle(({ params }) =>
      HttpResponse.json(toBookDetail(db, requireBook(db, params.id))),
    ),
  ),
  // F03 writes (staff): BookRequest in, BookDetail out.
  http.post(
    api('/books'),
    handle(async ({ request }) => {
      requireRole(db, request, STAFF)
      return HttpResponse.json(createBook(db, await request.json()), {
        status: 201,
      })
    }),
  ),
  http.put(
    api('/books/:id'),
    handle(async ({ request, params }) => {
      requireRole(db, request, STAFF)
      return HttpResponse.json(updateBook(db, params.id, await request.json()))
    }),
  ),
  http.delete(
    api('/books/:id'),
    handle(({ request, params }) => {
      const staff = requireRole(db, request, STAFF)
      deleteBook(db, params.id, staff)
      return noContent()
    }),
  ),
  http.get(
    api('/authors'),
    handle(({ request }) =>
      HttpResponse.json(listAuthors(db, query(request).get('q'))),
    ),
  ),
  http.get(
    api('/categories'),
    handle(({ request }) =>
      HttpResponse.json(
        listCategories(db, query(request).get('withCounts') === 'true'),
      ),
    ),
  ),
  http.get(
    api('/publishers'),
    handle(() => HttpResponse.json(listPublishers(db))),
  ),
  ...writeHandlers('/authors', createAuthor, updateAuthor, deleteAuthor),
  ...writeHandlers(
    '/categories',
    createCategory,
    updateCategory,
    deleteCategory,
  ),
  ...writeHandlers(
    '/publishers',
    createPublisher,
    updatePublisher,
    deletePublisher,
  ),
]
