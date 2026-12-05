import { nowIso, today } from '../clock.js'
import { MockError } from '../errors.js'
import { paginate } from '../paging.js'
import { audit, nextIdIn } from './audit.js'

const SORTS = [
  'relevance',
  'title,asc',
  'publicationYear,desc',
  'popularity,desc',
  'createdAt,desc',
]

// Accent- and case-insensitive text for matching ("nguyen" finds "Nguyễn").
export function fold(text) {
  return String(text ?? '')
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '')
    .replace(/đ/g, 'd')
    .replace(/Đ/g, 'D')
    .toLowerCase()
}

export const normalizeIsbn = (text) => String(text ?? '').replace(/[-\s]/g, '')

export function availability(db, bookId) {
  let available = 0
  let total = 0
  for (const c of db.copies) {
    if (c.bookId !== bookId || c.status === 'WITHDRAWN') continue
    total++
    if (c.status === 'AVAILABLE') available++
  }
  return { availableCopies: available, totalCopies: total }
}

// Proposal for F03/F05 BookSummary (UI shell): where to find the book and how
// many members wait for it. The shelf is that of an AVAILABLE copy, else of
// any copy still in the collection.
function shelfAndQueue(db, bookId) {
  const copies = db.copies.filter(
    (c) => c.bookId === bookId && c.status !== 'WITHDRAWN',
  )
  const shelf =
    copies.find((c) => c.status === 'AVAILABLE' && c.location) ??
    copies.find((c) => c.location)
  return {
    shelfLocation: shelf?.location ?? null,
    waitingCount: db.reservations.filter(
      (r) => r.bookId === bookId && r.status === 'PENDING',
    ).length,
  }
}

function rating(db, bookId) {
  const list = db.reviews.filter((r) => r.bookId === bookId)
  const sum = list.reduce((s, r) => s + r.rating, 0)
  return {
    averageRating: list.length ? Math.round((sum / list.length) * 10) / 10 : 0,
    reviewCount: list.length,
  }
}

export function requireBook(db, id) {
  const book = db.books.find((b) => b.id === Number(id))
  if (!book) {
    throw new MockError(404, 'Book not found', {
      code: 'BOOK_NOT_FOUND',
      params: { id },
    })
  }
  return book
}

const authorNames = (db, book) =>
  book.authorIds.map((id) => db.authors.find((a) => a.id === id)?.name)

export function toBookSummary(db, book) {
  return {
    id: book.id,
    isbn: book.isbn,
    title: book.title,
    authors: authorNames(db, book),
    coverUrl: book.coverUrl,
    categoryId: book.categoryIds[0] ?? null,
    language: book.language,
    publicationYear: book.publicationYear,
    ...availability(db, book.id),
    ...shelfAndQueue(db, book.id),
    ...rating(db, book.id),
  }
}

export function toBookDetail(db, book) {
  const publisher = db.publishers.find((p) => p.id === book.publisherId)
  const { authorIds, categoryIds, publisherId, ...rest } = book
  void publisherId
  return {
    ...rest,
    categoryId: categoryIds[0] ?? null,
    authors: authorIds.map((id) => ({
      id,
      name: db.authors.find((a) => a.id === id)?.name,
    })),
    categories: categoryIds.map((id) => ({
      id,
      name: db.categories.find((c) => c.id === id)?.name,
    })),
    publisher: publisher ? { id: publisher.id, name: publisher.name } : null,
    ...availability(db, book.id),
    ...shelfAndQueue(db, book.id),
    ...rating(db, book.id),
  }
}

const bad = (message, code, params) =>
  new MockError(400, message, { code, params })

function intParam(params, name) {
  const raw = params.get(name)
  if (raw == null || raw === '') return null
  const n = Number(raw)
  if (!Number.isInteger(n))
    throw bad(`Invalid ${name}`, 'INVALID_PARAM', { name })
  return n
}

const loanCount = (db, bookId) => {
  const ids = new Set(
    db.copies.filter((c) => c.bookId === bookId).map((c) => c.id),
  )
  return db.loans.filter((l) => ids.has(l.copyId)).length
}

// F05: keyword + filters (AND), sort, PageResponse<BookSummary>.
export function searchBooks(db, searchParams) {
  const q = (searchParams.get('q') ?? '').trim().slice(0, 100)
  const categoryId = intParam(searchParams, 'categoryId')
  const authorId = intParam(searchParams, 'authorId')
  const yearFrom = intParam(searchParams, 'yearFrom')
  const yearTo = intParam(searchParams, 'yearTo')
  const language = searchParams.get('language')
  const onlyAvailable =
    searchParams.get('available') === 'true' ||
    searchParams.get('availableOnly') === 'true'
  const sort = searchParams.get('sort') || (q ? 'relevance' : 'createdAt,desc')

  if (!SORTS.includes(sort)) {
    throw bad(`sort must be one of ${SORTS.join(', ')}`, 'INVALID_SORT', {
      allowed: SORTS.join(', '),
    })
  }
  if (yearFrom != null && yearTo != null && yearFrom > yearTo) {
    throw bad('yearFrom must not be after yearTo', 'INVALID_YEAR_RANGE')
  }

  const needle = fold(q)
  const isbnNeedle = normalizeIsbn(q)
  const score = (book) => {
    if (!q) return 0
    const title = fold(book.title)
    if (isbnNeedle && book.isbn === isbnNeedle) return 4
    if (title.startsWith(needle)) return 3
    if (title.includes(needle) || fold(book.subtitle).includes(needle)) return 2
    if (authorNames(db, book).some((n) => fold(n).includes(needle))) return 1
    return 0
  }

  let rows = db.books.filter((book) => {
    if (q && score(book) === 0) return false
    if (categoryId != null && !book.categoryIds.includes(categoryId))
      return false
    if (authorId != null && !book.authorIds.includes(authorId)) return false
    if (language && book.language !== language) return false
    if (yearFrom != null && !(book.publicationYear >= yearFrom)) return false
    if (yearTo != null && !(book.publicationYear <= yearTo)) return false
    return true
  })
  rows = rows.map((book) => ({ book, ...availability(db, book.id) }))
  if (onlyAvailable) rows = rows.filter((r) => r.availableCopies > 0)

  const by = {
    relevance: (a, b) => score(b.book) - score(a.book) || a.book.id - b.book.id,
    'title,asc': (a, b) => a.book.title.localeCompare(b.book.title),
    'publicationYear,desc': (a, b) =>
      (b.book.publicationYear ?? 0) - (a.book.publicationYear ?? 0),
    'popularity,desc': (a, b) =>
      loanCount(db, b.book.id) - loanCount(db, a.book.id),
    'createdAt,desc': (a, b) =>
      b.book.createdAt.localeCompare(a.book.createdAt) || b.book.id - a.book.id,
  }[sort]
  rows.sort(by)

  const noSort = new URLSearchParams(searchParams)
  noSort.delete('sort')
  return paginate(
    rows.map((r) => toBookSummary(db, r.book)),
    noSort,
  )
}

export function listCategories(db, withCounts) {
  return db.categories.map((c) => {
    const out = { id: c.id, name: c.name, description: c.description }
    if (withCounts) {
      out.bookCount = db.books.filter((b) =>
        b.categoryIds.includes(c.id),
      ).length
    }
    return out
  })
}

export function listAuthors(db, q) {
  const needle = fold(q)
  return db.authors
    .filter((a) => !needle || fold(a.name).includes(needle))
    .slice(0, 50)
    .map(({ id, name, bio }) => ({ id, name, bio }))
}

export const listPublishers = (db) =>
  db.publishers.map(({ id, name }) => ({ id, name }))

// ---------------------------------------------------------------- F03 writes

const invalid = (fieldErrors) =>
  new MockError(400, 'Validation failed', { code: 'validation', fieldErrors })
const conflict = (message, code, params) =>
  new MockError(409, message, { code, params })
const blank = (v) => v == null || !String(v).trim()

// ISBN-10 (last digit may be X) or ISBN-13, checksum verified (F03 BR-1).
export function isValidIsbn(raw) {
  const s = normalizeIsbn(raw).toUpperCase()
  if (/^\d{9}[\dX]$/.test(s)) {
    let sum = 0
    for (let i = 0; i < 10; i++)
      sum += (s[i] === 'X' ? 10 : Number(s[i])) * (10 - i)
    return sum % 11 === 0
  }
  if (/^\d{13}$/.test(s)) {
    let sum = 0
    for (let i = 0; i < 13; i++) sum += Number(s[i]) * (i % 2 ? 3 : 1)
    return sum % 10 === 0
  }
  return false
}

function idList(db, collection, ids, field, label) {
  if (!Array.isArray(ids) || ids.length === 0)
    return [[], { field, message: 'must not be empty' }]
  const clean = [...new Set(ids.map(Number))]
  const missing = clean.find((id) => !db[collection].some((x) => x.id === id))
  if (missing != null)
    return [clean, { field, message: `${label} ${missing} not found` }]
  return [clean, null]
}

// BookRequest → validated fields, or 400 with fieldErrors (F03 validation).
function readBookRequest(db, body = {}) {
  const errors = []
  const isbn = normalizeIsbn(body.isbn).toUpperCase()
  if (!isValidIsbn(isbn))
    errors.push({ field: 'isbn', message: 'Invalid ISBN' })
  if (blank(body.title) || String(body.title).trim().length > 255)
    errors.push({ field: 'title', message: 'must not be blank (max 255)' })
  if (body.subtitle != null && String(body.subtitle).length > 255)
    errors.push({ field: 'subtitle', message: 'size must be at most 255' })
  if (body.description != null && String(body.description).length > 5000)
    errors.push({ field: 'description', message: 'size must be at most 5000' })
  if (!blank(body.coverUrl) && !/^https?:\/\/\S+$/i.test(body.coverUrl))
    errors.push({
      field: 'coverUrl',
      message: 'must start with http:// or https://',
    })
  const year = body.publicationYear
  const thisYear = Number(today().slice(0, 4))
  if (year != null && year !== '') {
    if (!Number.isInteger(Number(year)) || year < 1450 || year > thisYear)
      errors.push({
        field: 'publicationYear',
        message: `must be between 1450 and ${thisYear}`,
      })
  }
  if (
    body.pages != null &&
    body.pages !== '' &&
    !(Number.isInteger(Number(body.pages)) && body.pages > 0)
  )
    errors.push({ field: 'pages', message: 'must be a positive number' })
  const [authorIds, authorErr] = idList(
    db,
    'authors',
    body.authorIds,
    'authorIds',
    'Author',
  )
  const [categoryIds, categoryErr] = idList(
    db,
    'categories',
    body.categoryIds,
    'categoryIds',
    'Category',
  )
  if (authorErr) errors.push(authorErr)
  if (categoryErr) errors.push(categoryErr)
  const publisherId =
    body.publisherId == null || body.publisherId === ''
      ? null
      : Number(body.publisherId)
  if (publisherId != null && !db.publishers.some((p) => p.id === publisherId))
    errors.push({
      field: 'publisherId',
      message: `Publisher ${publisherId} not found`,
    })
  if (errors.length) throw invalid(errors)
  return {
    isbn,
    title: String(body.title).trim(),
    subtitle: blank(body.subtitle) ? null : String(body.subtitle).trim(),
    publisherId,
    publicationYear: year == null || year === '' ? null : Number(year),
    language: blank(body.language) ? null : String(body.language).trim(),
    pages: body.pages == null || body.pages === '' ? null : Number(body.pages),
    description: blank(body.description) ? null : String(body.description),
    coverUrl: blank(body.coverUrl) ? null : String(body.coverUrl).trim(),
    authorIds,
    categoryIds,
  }
}

function assertIsbnFree(db, isbn, exceptId) {
  if (db.books.some((b) => b.isbn === isbn && b.id !== exceptId))
    throw conflict('A book with this ISBN already exists', 'ISBN_EXISTS', {
      isbn,
    })
}

// POST /books (staff) → 201 BookDetail.
export function createBook(db, body) {
  const fields = readBookRequest(db, body)
  assertIsbnFree(db, fields.isbn)
  const now = nowIso()
  const book = {
    id: nextIdIn(db.books),
    ...fields,
    createdAt: now,
    updatedAt: now,
  }
  db.books.push(book)
  return toBookDetail(db, book)
}

// PUT /books/{id} (staff) → 200 BookDetail.
export function updateBook(db, id, body) {
  const book = requireBook(db, id)
  const fields = readBookRequest(db, body)
  assertIsbnFree(db, fields.isbn, book.id)
  Object.assign(book, fields, { updatedAt: nowIso() })
  return toBookDetail(db, book)
}

// DELETE /books/{id} (staff): only without copies (BR-3), audited.
export function deleteBook(db, id, actor) {
  const book = requireBook(db, id)
  if (db.copies.some((c) => c.bookId === book.id))
    throw conflict('Remove or withdraw its copies first', 'BOOK_HAS_COPIES', {
      id: book.id,
    })
  db.books = db.books.filter((b) => b.id !== book.id)
  audit(db, {
    actorId: actor?.id ?? null,
    action: 'BOOK_DELETED',
    entityType: 'BOOK',
    entityId: book.id,
    details: { isbn: book.isbn, title: book.title },
  })
}

// Authors, categories, publishers: one shape of CRUD (F03 BR-4, BR-5).
function lookupResource({ collection, code, label }) {
  return (db, id) => {
    const item = db[collection].find((x) => x.id === Number(id))
    if (!item)
      throw new MockError(404, `${label} not found`, {
        code: `${code}_NOT_FOUND`,
        params: { id },
      })
    return item
  }
}

function nameField(body, max) {
  if (blank(body?.name) || String(body.name).trim().length > max)
    throw invalid([
      { field: 'name', message: `must not be blank (max ${max})` },
    ])
  return String(body.name).trim()
}

function assertNameFree(db, collection, code, label, name, exceptId) {
  const folded = name.toLowerCase()
  if (
    db[collection].some(
      (x) => x.name.toLowerCase() === folded && x.id !== exceptId,
    )
  )
    throw conflict(
      `A ${label.toLowerCase()} with this name already exists`,
      `${code}_EXISTS`,
      { name },
    )
}

function assertUnused(db, field, item, code, label) {
  const used = (b) =>
    Array.isArray(b[field]) ? b[field].includes(item.id) : b[field] === item.id
  if (db.books.some(used))
    throw conflict(`${label} is used by a book`, `${code}_IN_USE`, {
      id: item.id,
    })
}

const requireAuthor = lookupResource({
  collection: 'authors',
  code: 'AUTHOR',
  label: 'Author',
})
const requireCategory = lookupResource({
  collection: 'categories',
  code: 'CATEGORY',
  label: 'Category',
})
const requirePublisher = lookupResource({
  collection: 'publishers',
  code: 'PUBLISHER',
  label: 'Publisher',
})

const toAuthor = ({ id, name, bio }) => ({ id, name, bio })
const toCategory = ({ id, name, description }) => ({ id, name, description })
const toPublisher = ({ id, name }) => ({ id, name })

function stamp(item) {
  const now = nowIso()
  return { ...item, createdAt: now, updatedAt: now }
}

export function createAuthor(db, body) {
  const author = stamp({
    id: nextIdIn(db.authors),
    name: nameField(body, 150),
    bio: blank(body?.bio) ? null : String(body.bio),
  })
  db.authors.push(author)
  return toAuthor(author)
}

export function updateAuthor(db, id, body) {
  const author = requireAuthor(db, id)
  Object.assign(author, {
    name: nameField(body, 150),
    bio: blank(body?.bio) ? null : String(body.bio),
    updatedAt: nowIso(),
  })
  return toAuthor(author)
}

export function deleteAuthor(db, id) {
  const author = requireAuthor(db, id)
  assertUnused(db, 'authorIds', author, 'AUTHOR', 'Author')
  db.authors = db.authors.filter((a) => a.id !== author.id)
}

export function createCategory(db, body) {
  const name = nameField(body, 100)
  assertNameFree(db, 'categories', 'CATEGORY', 'Category', name)
  const category = stamp({
    id: nextIdIn(db.categories),
    name,
    description: blank(body?.description) ? null : String(body.description),
  })
  db.categories.push(category)
  return toCategory(category)
}

export function updateCategory(db, id, body) {
  const category = requireCategory(db, id)
  const name = nameField(body, 100)
  assertNameFree(db, 'categories', 'CATEGORY', 'Category', name, category.id)
  Object.assign(category, {
    name,
    description: blank(body?.description)
      ? category.description
      : String(body.description),
    updatedAt: nowIso(),
  })
  return toCategory(category)
}

export function deleteCategory(db, id) {
  const category = requireCategory(db, id)
  assertUnused(db, 'categoryIds', category, 'CATEGORY', 'Category')
  db.categories = db.categories.filter((c) => c.id !== category.id)
}

export function createPublisher(db, body) {
  const name = nameField(body, 150)
  assertNameFree(db, 'publishers', 'PUBLISHER', 'Publisher', name)
  const publisher = stamp({ id: nextIdIn(db.publishers), name })
  db.publishers.push(publisher)
  return toPublisher(publisher)
}

export function updatePublisher(db, id, body) {
  const publisher = requirePublisher(db, id)
  const name = nameField(body, 150)
  assertNameFree(db, 'publishers', 'PUBLISHER', 'Publisher', name, publisher.id)
  Object.assign(publisher, { name, updatedAt: nowIso() })
  return toPublisher(publisher)
}

export function deletePublisher(db, id) {
  const publisher = requirePublisher(db, id)
  assertUnused(db, 'publisherId', publisher, 'PUBLISHER', 'Publisher')
  db.publishers = db.publishers.filter((p) => p.id !== publisher.id)
}

// F04
export function toCopyResponse(db, copy) {
  const book = db.books.find((b) => b.id === copy.bookId)
  return {
    id: copy.id,
    barcode: copy.barcode,
    status: copy.status,
    location: copy.location,
    acquiredAt: copy.acquiredAt,
    book: { id: book.id, title: book.title, isbn: book.isbn },
  }
}

export const normalizeBarcode = (text) =>
  String(text ?? '')
    .trim()
    .toUpperCase()

export function findCopyByBarcode(db, barcode) {
  const code = normalizeBarcode(barcode)
  const copy = db.copies.find((c) => c.barcode === code)
  if (!copy) {
    throw new MockError(404, 'Copy not found', {
      code: 'COPY_NOT_FOUND',
      params: { barcode: code },
    })
  }
  return copy
}

// F12
export function toReviewResponse(db, review) {
  const member = db.users.find((u) => u.id === review.memberId)
  return {
    id: review.id,
    bookId: review.bookId,
    rating: review.rating,
    comment: review.comment,
    createdAt: review.createdAt,
    updatedAt: review.updatedAt,
    member: { id: member.id, fullName: member.fullName },
  }
}

export function listReviews(db, bookId, searchParams) {
  const book = requireBook(db, bookId)
  const mine = db.reviews
    .filter((r) => r.bookId === book.id)
    .sort((a, b) => b.createdAt.localeCompare(a.createdAt) || b.id - a.id)
    .map((r) => toReviewResponse(db, r))
  const noSort = new URLSearchParams(searchParams)
  noSort.delete('sort')
  return {
    ...paginate(mine, noSort),
    averageRating: rating(db, book.id).averageRating,
  }
}

export function validateReview({ rating: value, comment } = {}) {
  const fieldErrors = []
  if (!Number.isInteger(value) || value < 1 || value > 5)
    fieldErrors.push({ field: 'rating', message: 'must be between 1 and 5' })
  if (comment != null && String(comment).length > 2000)
    fieldErrors.push({ field: 'comment', message: 'size must be at most 2000' })
  if (fieldErrors.length)
    throw new MockError(400, 'Validation failed', {
      code: 'validation',
      fieldErrors,
    })
}

export function requireReview(db, id) {
  const review = db.reviews.find((r) => r.id === Number(id))
  if (!review) {
    throw new MockError(404, 'Review not found', {
      code: 'REVIEW_NOT_FOUND',
      params: { id },
    })
  }
  return review
}

export function hasReturnedLoan(db, memberId, bookId) {
  const copyIds = new Set(
    db.copies.filter((c) => c.bookId === bookId).map((c) => c.id),
  )
  return db.loans.some(
    (l) =>
      l.memberId === memberId &&
      l.status === 'RETURNED' &&
      copyIds.has(l.copyId),
  )
}
