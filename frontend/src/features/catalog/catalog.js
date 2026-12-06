// F03 catalog lists (authors, categories, publishers): pure helpers for the
// Catalog page, kept free of React and the API so they run under node --test.

export const CATALOG_TABS = ['authors', 'categories', 'publishers']

// The longest name each resource accepts, and its optional second field.
export const RESOURCE_FIELDS = {
  authors: { nameMax: 150, extra: 'bio' },
  categories: { nameMax: 100, extra: 'description' },
  publishers: { nameMax: 150, extra: null },
}

// The server returns at most this many authors for one search.
export const AUTHOR_LIMIT = 50

export const NEW_ROW = 'new'

export function tabOfPath(pathname) {
  const last = String(pathname ?? '')
    .split('/')
    .filter(Boolean)
    .pop()
  return CATALOG_TABS.includes(last) ? last : CATALOG_TABS[0]
}

// Lower case without Vietnamese marks, so "nxb giao duc" finds
// "NXB Giáo dục Việt Nam".
export function foldText(text) {
  return String(text ?? '')
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '')
    .replace(/[đĐ]/g, 'd')
    .toLowerCase()
    .trim()
}

export function filterByName(items, query) {
  const needle = foldText(query)
  if (!needle) return items
  return items.filter((item) => foldText(item.name).includes(needle))
}

export const sortByName = (items) =>
  [...items].sort((a, b) => a.name.localeCompare(b.name, 'vi'))

// The request body for one resource: the name trimmed, and the optional field
// sent as null when blank so that saving an empty box clears it.
export function toCatalogBody(tab, values) {
  const { extra } = RESOURCE_FIELDS[tab]
  const body = { name: String(values?.name ?? '').trim() }
  if (extra) {
    const value = String(values?.[extra] ?? '').trim()
    body[extra] = value || null
  }
  return body
}

// Form values for the row being edited.
export function toRowValues(tab, item) {
  const { extra } = RESOURCE_FIELDS[tab]
  const values = { name: item?.name ?? '' }
  if (extra) values[extra] = item?.[extra] ?? ''
  return values
}

// 409 codes that belong on the name box rather than in a toast.
export const isNameConflict = (code) => /_EXISTS$/.test(code ?? '')
