import { useTranslation } from 'react-i18next'
import DateText from '../../components/DateText.jsx'
import MoneyText from '../../components/MoneyText.jsx'
import StatusChip from '../../components/StatusChip.jsx'
import { detailRows } from './auditView.js'
import './audit.css'

function DetailValue({ kind, value }) {
  const { t } = useTranslation(['fines', 'nav'])
  if (kind === 'money') return <MoneyText amount={value} />
  if (kind === 'date') return <DateText value={value} />
  if (kind === 'userStatus') return <StatusChip kind="user" status={value} />
  if (kind === 'method')
    return t(`fines:method.${value}`, { defaultValue: String(value) })
  if (kind === 'role') return t(`nav:role.${value}`, { defaultValue: value })
  return String(value)
}

// An audit entry's `details` as a small key/value list.
export default function AuditDetails({ details }) {
  const { t } = useTranslation('audit')
  const rows = detailRows(details)
  if (!rows.length) return <span className="audit-muted">{t('noDetails')}</span>
  return (
    <dl className="audit-details">
      {rows.map((r) => (
        <div key={r.key}>
          <dt>{t(`detail.${r.key}`, { defaultValue: r.key })}</dt>
          <dd>
            <DetailValue kind={r.kind} value={r.value} />
          </dd>
        </div>
      ))}
    </dl>
  )
}
