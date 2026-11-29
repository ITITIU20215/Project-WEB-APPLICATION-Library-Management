import { Tag } from 'antd'
import { useTranslation } from 'react-i18next'
import { tokens } from '../theme/tokens.js'
import { statusStyle } from './statusStyle.js'

export default function StatusChip({ kind, status }) {
  const { t } = useTranslation()
  const colors = tokens.status[statusStyle(kind, status)]
  const label = t(`common:status.${kind}.${status}`, { defaultValue: status })
  return (
    <Tag
      variant="filled"
      style={{
        margin: 0,
        background: colors?.bg ?? tokens.line,
        color: colors?.fg ?? tokens.muted,
        fontWeight: 500,
      }}
    >
      {label}
    </Tag>
  )
}
