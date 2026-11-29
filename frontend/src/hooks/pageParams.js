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

export function writePageParams(searchParams, { page, size }) {
  const next = new URLSearchParams(searchParams)
  next.set('page', String(page))
  next.set('size', String(size))
  return next
}
