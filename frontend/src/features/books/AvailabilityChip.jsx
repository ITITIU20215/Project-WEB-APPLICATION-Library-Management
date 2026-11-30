import { Tag } from 'antd'
import { useTranslation } from 'react-i18next'
import { tokens } from '../../theme/tokens.js'

// "Còn 3/8 bản", or "Hết bản · 2 người đang chờ".
export default function AvailabilityChip({ available, total, waiting = 0 }) {
  const { t } = useTranslation('books')
  let tone = 'success'
  let label = t('availability.available', { available, total })
  if (!total) {
    tone = null
    label = t('availability.noCopies')
  } else if (!available) {
    tone = 'warning'
    label = waiting
      ? t('availability.noneWaiting', { count: waiting })
      : t('availability.none')
  }
  const colors = tone
    ? tokens.status[tone]
    : { bg: tokens.line, fg: tokens.muted }
  return (
    <Tag
      variant="filled"
      style={{
        margin: 0,
        background: colors.bg,
        color: colors.fg,
        fontWeight: 500,
        fontVariantNumeric: 'tabular-nums',
      }}
    >
      {label}
    </Tag>
  )
}
