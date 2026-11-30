import { MockError } from '../errors.js'
import { paginate } from '../paging.js'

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
