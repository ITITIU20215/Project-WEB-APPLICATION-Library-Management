import { http, HttpResponse } from 'msw'
import { db } from '../db.js'
import { api, handle } from '../http.js'
import { paginate } from '../paging.js'
import {
  listAuthors,
  listCategories,
  listPublishers,
  requireBook,
  toBookDetail,
  toBookSummary,
} from '../services/catalog.js'

const query = (request) => new URL(request.url).searchParams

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
]
