export const MOCK_TODAY = '2026-11-29'
const MOCK_NOW = '2026-11-29T02:00:00.000Z'

export const today = () => MOCK_TODAY
export const nowIso = () => MOCK_NOW

const DAY_MS = 86400000
// Asia/Ho_Chi_Minh is UTC+7 all year (no daylight saving).
const LIBRARY_OFFSET_MS = 7 * 3600000

// The library's calendar day (yyyy-MM-dd) of a UTC timestamp, as the backend
// counts days for date filters.
export const libraryDay = (iso) =>
  new Date(Date.parse(iso) + LIBRARY_OFFSET_MS).toISOString().slice(0, 10)
const toMs = (date) => Date.parse(`${date}T00:00:00Z`)

export function addDays(date, n) {
  return new Date(toMs(date) + n * DAY_MS).toISOString().slice(0, 10)
}

export function daysBetween(from, to) {
  return Math.round((toMs(to) - toMs(from)) / DAY_MS)
}
