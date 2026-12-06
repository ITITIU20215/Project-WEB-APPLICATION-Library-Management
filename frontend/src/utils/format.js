export const LIBRARY_TZ = 'Asia/Ho_Chi_Minh'

const DATE_ONLY = /^(\d{4})-(\d{2})-(\d{2})$/
const ZONELESS = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}(:\d{2}(\.\d+)?)?$/

// Backend timestamps are UTC LocalDateTime without an offset.
function toDate(value) {
  if (typeof value === 'string' && ZONELESS.test(value)) {
    return new Date(`${value}Z`)
  }
  return new Date(value)
}

const EN_MONTHS = [
  'Jan',
  'Feb',
  'Mar',
  'Apr',
  'May',
  'Jun',
  'Jul',
  'Aug',
  'Sep',
  'Oct',
  'Nov',
  'Dec',
]

function localeOf(lang) {
  return lang === 'vi' ? 'vi-VN' : 'en-US'
}

function partsOf(date, options) {
  const out = {}
  for (const p of new Intl.DateTimeFormat('en-US', {
    timeZone: LIBRARY_TZ,
    hourCycle: 'h23',
    ...options,
  }).formatToParts(date)) {
    out[p.type] = p.value
  }
  return out
}

function dateParts(value) {
  if (typeof value === 'string') {
    const m = DATE_ONLY.exec(value)
    if (m) return { year: m[1], month: m[2], day: m[3] }
  }
  return partsOf(toDate(value), {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  })
}

// The mock modes pin "today" to the mock clock (src/mocks/clock.js), so
// pages agree with the mock data. null means the real clock.
let pinnedToday = null
export function pinLibraryToday(date) {
  pinnedToday = date
}

// Today's date (yyyy-MM-dd) in the library time zone.
export function libraryToday(now) {
  if (now === undefined && pinnedToday) return pinnedToday
  const { year, month, day } = partsOf(now ?? new Date(), {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  })
  return `${year}-${month}-${day}`
}

export function formatDate(value, lang) {
  const { year, month, day } = dateParts(value)
  if (lang === 'vi') return `${day}/${month}/${year}`
  return `${day} ${EN_MONTHS[Number(month) - 1]} ${year}`
}

export function formatDateTime(value, lang) {
  const t = partsOf(toDate(value), {
    hour: '2-digit',
    minute: '2-digit',
  })
  return `${formatDate(value, lang)} ${t.hour}:${t.minute}`
}

export function formatMoney(amount, lang) {
  return new Intl.NumberFormat(localeOf(lang), {
    style: 'currency',
    currency: 'VND',
  }).format(Number(amount))
}
