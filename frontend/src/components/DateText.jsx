import { useLanguage } from '../i18n/useLanguage.js'
import { formatDate, formatDateTime } from '../utils/format.js'

function safeFormat(value, withTime, lang) {
  try {
    return withTime ? formatDateTime(value, lang) : formatDate(value, lang)
  } catch {
    return null
  }
}

export default function DateText({ value, withTime = false }) {
  const { lang } = useLanguage()
  if (value === null || value === undefined || value === '') return '—'
  const text = safeFormat(value, withTime, lang)
  if (!text) return '—'
  return <span style={{ fontVariantNumeric: 'tabular-nums' }}>{text}</span>
}
