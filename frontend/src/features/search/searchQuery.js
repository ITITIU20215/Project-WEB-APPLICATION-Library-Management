import { readPageParams } from '../../hooks/pageParams.js'

// UI sort keys (kept in the URL) → F05 sort values (sent to the API).
export const SORTS = {
  relevance: 'relevance',
  title: 'title,asc',
  year: 'publicationYear,desc',
  popular: 'popularity,desc',
  newest: 'createdAt,desc',
}
export const SORT_KEYS = Object.keys(SORTS)
export const LANGUAGES = ['vi', 'en']

const MAX_Q = 100
const DEFAULT_SIZE = 20

export const DEFAULT_QUERY = Object.freeze({
  q: '',
  categoryId: null,
  language: null,
  yearFrom: null,
  yearTo: null,
  availableOnly: false,
  sort: null,
  page: 0,
  size: DEFAULT_SIZE,
})

function positiveInt(raw) {
  if (raw == null || !/^\d+$/.test(String(raw).trim())) return null
  const n = Number(raw)
  return n > 0 ? n : null
}

// Pure: reads only the params the search page knows. `overrides.categoryId`
// comes from the /categories/:id route and wins over the query string.
export function parseSearchQuery(searchParams, overrides = {}) {
  const q = (searchParams.get('q') ?? '').trim().slice(0, MAX_Q)
  const categoryId =
    positiveInt(overrides.categoryId) ??
    positiveInt(searchParams.get('category'))
  const language = LANGUAGES.includes(searchParams.get('language'))
    ? searchParams.get('language')
    : null
  let yearFrom = positiveInt(searchParams.get('yearFrom'))
  let yearTo = positiveInt(searchParams.get('yearTo'))
  if (yearFrom != null && yearTo != null && yearFrom > yearTo) {
    ;[yearFrom, yearTo] = [yearTo, yearFrom]
  }
  const sort = SORT_KEYS.includes(searchParams.get('sort'))
    ? searchParams.get('sort')
    : null
  const { page, size } = readPageParams(searchParams)
  return {
    q,
    categoryId,
    language,
    yearFrom,
    yearTo,
    availableOnly: searchParams.get('available') === 'true',
    sort,
    page,
    size,
  }
}

// The URL form; defaults are left out so links stay short.
export function toSearchParams(query) {
  const p = new URLSearchParams()
  if (query.q) p.set('q', query.q)
  if (query.categoryId != null) p.set('category', String(query.categoryId))
  if (query.language) p.set('language', query.language)
  if (query.yearFrom != null) p.set('yearFrom', String(query.yearFrom))
  if (query.yearTo != null) p.set('yearTo', String(query.yearTo))
  if (query.availableOnly) p.set('available', 'true')
  if (query.sort) p.set('sort', query.sort)
  if (query.page > 0) p.set('page', String(query.page))
  if (query.size !== DEFAULT_SIZE) p.set('size', String(query.size))
  return p
}

// The sort the results are actually in (F05 BR-3 defaults).
export const sortKeyOf = (query) =>
  query.sort ?? (query.q ? 'relevance' : 'newest')

// The F05 request parameters for GET /books/search.
export function toApiParams(query) {
  const params = {}
  if (query.q) params.q = query.q
  if (query.categoryId != null) params.categoryId = query.categoryId
  if (query.language) params.language = query.language
  if (query.yearFrom != null) params.yearFrom = query.yearFrom
  if (query.yearTo != null) params.yearTo = query.yearTo
  if (query.availableOnly) params.available = true
  if (query.sort) params.sort = SORTS[query.sort]
  params.page = query.page
  params.size = query.size
  return params
}

// The patch that clears every filter but keeps q and sort.
export const NO_FILTERS = Object.freeze({
  categoryId: null,
  language: null,
  yearFrom: null,
  yearTo: null,
  availableOnly: false,
})

// Count of filters set apart from q and sort (for the phone filter button).
export const activeFilterCount = (query) =>
  [
    query.categoryId != null,
    query.language != null,
    query.yearFrom != null || query.yearTo != null,
    query.availableOnly,
  ].filter(Boolean).length
