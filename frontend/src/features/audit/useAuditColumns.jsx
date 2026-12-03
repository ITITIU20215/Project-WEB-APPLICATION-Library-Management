import { useTranslation } from 'react-i18next'
import DateText from '../../components/DateText.jsx'
import AuditDetails from './AuditDetails.jsx'
import { recordId } from './auditView.js'

// Audit row columns. The History tab shows details inline; the audit page
// adds the record column and expands the details instead.
export function useAuditColumns({
  withRecord = false,
  withDetails = true,
} = {}) {
  const { t } = useTranslation('audit')
  return [
    {
      key: 'time',
      title: t('col.time'),
      render: (_, e) => <DateText value={e.createdAt} withTime />,
    },
    {
      key: 'actor',
      title: t('col.actor'),
      render: (_, e) => e.actor?.fullName ?? t('system'),
    },
    {
      key: 'action',
      title: t('col.action'),
      render: (_, e) => t(`action.${e.action}`, { defaultValue: e.action }),
    },
    withRecord && {
      key: 'record',
      title: t('col.record'),
      render: (_, e) =>
        t(`entity.${e.entityType}`, {
          id: recordId(e),
          defaultValue: `${e.entityType} #${recordId(e)}`,
        }),
    },
    withDetails && {
      key: 'details',
      title: '',
      render: (_, e) => <AuditDetails details={e.details} />,
    },
  ].filter(Boolean)
}
