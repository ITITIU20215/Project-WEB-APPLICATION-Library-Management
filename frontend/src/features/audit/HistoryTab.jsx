import { useTranslation } from 'react-i18next'
import { listAuditLogs } from '../../api/audit.js'
import DataTable from '../../components/DataTable.jsx'
import { useAuditColumns } from './useAuditColumns.jsx'

// F13: one record's history (Admin only; callers hide it for others).
export default function HistoryTab({ entityType, entityId }) {
  const { t } = useTranslation('audit')
  const columns = useAuditColumns()
  return (
    <DataTable
      columns={columns}
      fetchPage={listAuditLogs}
      filters={{ entityType, entityId }}
      emptyMessage={t('empty')}
    />
  )
}
