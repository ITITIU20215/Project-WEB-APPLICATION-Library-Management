const DEFAULT_SIZE = 20
const MAX_SIZE = 100

function compare(a, b) {
  if (a == null && b == null) return 0
  if (a == null) return -1
  if (b == null) return 1
  if (typeof a === 'number' && typeof b === 'number') return a - b
  return String(a).localeCompare(String(b))
}

export function paginate(items, searchParams) {
  const page = Math.max(0, Number.parseInt(searchParams.get('page'), 10) || 0)
  const rawSize = Number.parseInt(searchParams.get('size'), 10)
  const size = Math.min(MAX_SIZE, rawSize > 0 ? rawSize : DEFAULT_SIZE)

  let list = items
  const sort = searchParams.get('sort')
  if (sort) {
    const [field, dir] = sort.split(',')
    const sign = dir === 'desc' ? -1 : 1
    list = [...items].sort((a, b) => sign * compare(a[field], b[field]))
  }

  const totalElements = list.length
  return {
    content: list.slice(page * size, page * size + size),
    page,
    size,
    totalElements,
    totalPages: Math.ceil(totalElements / size),
  }
}
