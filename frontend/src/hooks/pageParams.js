const DEFAULT_SIZE = 20
const MAX_SIZE = 100

function toInt(value) {
  const n = Number.parseInt(value, 10)
  return Number.isFinite(n) ? n : NaN
}

// page is 0-based, like the API.
export function readPageParams(searchParams) {
  const page = toInt(searchParams.get('page'))
  const size = toInt(searchParams.get('size'))
  return {
    page: page >= 0 ? page : 0,
    size: size >= 1 ? Math.min(size, MAX_SIZE) : DEFAULT_SIZE,
  }
}

// Sets (or, for an empty value, removes) one list filter and goes back to
// the first page.
export function writeFilterParam(searchParams, key, value) {
  const next = new URLSearchParams(searchParams)
  if (value === null || value === undefined || value === '' || value === false)
    next.delete(key)
  else next.set(key, String(value))
  next.delete('page')
  return next
}

// The filters a list page reads from the URL: strings as they are, `ids` as
// positive numbers and `flags` as true; anything missing or invalid is left out.
export function readFilters(
  searchParams,
  { strings = [], ids = [], flags = [] },
) {
  const out = {}
  for (const key of strings) {
    const v = searchParams.get(key)?.trim()
    if (v) out[key] = v
  }
  for (const key of ids) {
    const n = Number(searchParams.get(key))
    if (Number.isInteger(n) && n > 0) out[key] = n
  }
  for (const key of flags) {
    if (searchParams.get(key) === 'true') out[key] = true
  }
  return out
}

export function writePageParams(searchParams, { page, size }) {
  const next = new URLSearchParams(searchParams)
  next.set('page', String(page))
  next.set('size', String(size))
  return next
}
