import { http, HttpResponse } from 'msw'
import { db } from '../db.js'
import { api, handle } from '../http.js'
import { searchBooks } from '../services/catalog.js'

export const searchHandlers = [
  http.get(
    api('/books/search'),
    handle(({ request }) =>
      HttpResponse.json(searchBooks(db, new URL(request.url).searchParams)),
    ),
  ),
]
