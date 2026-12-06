import { useTranslation } from 'react-i18next'
import { useSettingText } from '../settings/useSettingText.js'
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
  const setting = useSettingText()
  // A setting has no numeric id: show its name instead of its key.
  const recordLabel = (e) =>
    e.entityType === 'SETTING' ? setting.label(recordId(e)) : recordId(e)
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
          id: recordLabel(e),
          defaultValue: `${e.entityType} #${recordLabel(e)}`,
        }),
    },
    withDetails && {
      key: 'details',
      title: '',
      render: (_, e) => <AuditDetails details={e.details} action={e.action} />,
    },
  ].filter(Boolean)
}
