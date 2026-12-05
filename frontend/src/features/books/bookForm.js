import { normalizeIsbn } from '../../utils/isbn.js'

// Pure mapping between BookDetail, the form values and BookRequest (F03).

const text = (v) => {
  const s = v == null ? '' : String(v).trim()
  return s === '' ? null : s
}
const number = (v) => (v == null || v === '' ? null : Number(v))

export const EMPTY_BOOK = {
  isbn: '',
  title: '',
  subtitle: '',
  authorIds: [],
  categoryIds: [],
  publisherId: null,
  publicationYear: null,
  language: null,
  pages: null,
  coverUrl: '',
  description: '',
}

export function toFormValues(book) {
  return {
    isbn: book.isbn ?? '',
    title: book.title ?? '',
    subtitle: book.subtitle ?? '',
    authorIds: (book.authors ?? []).map((a) => a.id),
    categoryIds: (book.categories ?? []).map((c) => c.id),
    publisherId: book.publisher?.id ?? null,
    publicationYear: book.publicationYear ?? null,
    language: book.language ?? null,
    pages: book.pages ?? null,
    coverUrl: book.coverUrl ?? '',
    description: book.description ?? '',
  }
}

export function toBookRequest(values) {
  return {
    isbn: normalizeIsbn(values.isbn).toUpperCase(),
    title: text(values.title),
    subtitle: text(values.subtitle),
    authorIds: values.authorIds ?? [],
    categoryIds: values.categoryIds ?? [],
    publisherId: number(values.publisherId),
    publicationYear: number(values.publicationYear),
    language: text(values.language),
    pages: number(values.pages),
    coverUrl: text(values.coverUrl),
    description: text(values.description),
  }
}

// Select options from several { id, name } lists, first one wins, so the
// authors already on the book keep their label while the search changes.
export function mergeOptions(...lists) {
  const seen = new Map()
  for (const list of lists)
    for (const item of list ?? [])
      if (item && !seen.has(item.id)) seen.set(item.id, item)
  return [...seen.values()].map((item) => ({
    value: item.id,
    label: item.name,
  }))
}
