import { useTranslation } from 'react-i18next'
import DateText from '../../components/DateText.jsx'
import MoneyText from '../../components/MoneyText.jsx'
import StatusChip from '../../components/StatusChip.jsx'
import { toNumber } from '../settings/settings.js'
import { useSettingText } from '../settings/useSettingText.js'
import { detailRows } from './auditView.js'
import './audit.css'

function DetailValue({ row }) {
  const { kind, value } = row
  const { t } = useTranslation(['fines', 'nav'])
  const setting = useSettingText()
  if (kind === 'money') return <MoneyText amount={value} />
  if (kind === 'date') return <DateText value={value} />
  if (kind === 'userStatus') return <StatusChip kind="user" status={value} />
  if (kind === 'copyStatus') return <StatusChip kind="copy" status={value} />
  if (kind === 'method')
    return t(`fines:method.${value}`, { defaultValue: String(value) })
  if (kind === 'role') return t(`nav:role.${value}`, { defaultValue: value })
  if (kind === 'setting') return setting.label(String(value))
  if (kind === 'settingValue') {
    const n = toNumber(value)
    return n == null ? String(value) : setting.value(row.unit, n)
  }
  return String(value)
}

// An audit entry's `details` as a small key/value list. `action` tells how
// to read `from` and `to` (a role, a status or a setting's value).
export default function AuditDetails({ details, action }) {
  const { t } = useTranslation('audit')
  const rows = detailRows(details, action)
  if (!rows.length) return <span className="audit-muted">{t('noDetails')}</span>
  return (
    <dl className="audit-details">
      {rows.map((r) => (
        <div key={r.key}>
          <dt>{t(`detail.${r.key}`, { defaultValue: r.key })}</dt>
          <dd>
            <DetailValue row={r} />
          </dd>
        </div>
      ))}
    </dl>
  )
}
