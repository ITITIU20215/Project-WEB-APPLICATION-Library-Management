import { useLanguage } from '../i18n/useLanguage.js'
import { formatMoney } from '../utils/format.js'

export default function MoneyText({ amount }) {
  const { lang } = useLanguage()
  if (amount === null || amount === undefined || amount === '') return '—'
  const n = Number(amount)
  if (!Number.isFinite(n)) return '—'
  return (
    <span style={{ fontVariantNumeric: 'tabular-nums' }}>
      {formatMoney(n, lang)}
    </span>
  )
}
