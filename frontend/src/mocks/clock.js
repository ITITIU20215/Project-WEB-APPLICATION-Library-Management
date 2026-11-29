export const MOCK_TODAY = '2026-11-29'
const MOCK_NOW = '2026-11-29T02:00:00.000Z'

export const today = () => MOCK_TODAY
export const nowIso = () => MOCK_NOW

const DAY_MS = 86400000
const toMs = (date) => Date.parse(`${date}T00:00:00Z`)

export function addDays(date, n) {
  return new Date(toMs(date) + n * DAY_MS).toISOString().slice(0, 10)
}

export function daysBetween(from, to) {
  return Math.round((toMs(to) - toMs(from)) / DAY_MS)
}
