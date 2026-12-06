import { useState } from 'react'
import { Button, Drawer, Grid, Pagination, Skeleton } from 'antd'
import { HistoryOutlined } from '@ant-design/icons'
import { useTranslation } from 'react-i18next'
import { listAuditLogs } from '../../api/audit.js'
import DateText from '../../components/DateText.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import ErrorState from '../../components/ErrorState.jsx'
import { useApi } from '../../hooks/useApi.js'
import AuditDetails from './AuditDetails.jsx'
import './audit.css'

const PAGE_SIZE = 10

function recordName(t, entityType, entityId) {
  return t(`entity.${entityType}`, {
    id: entityId,
    defaultValue: `${entityType} #${entityId}`,
  })
}

// F13: the row button that opens a record's history (Admin only; callers
// hide it for others).
export function HistoryButton({ entityType, entityId, onOpen }) {
  const { t } = useTranslation('audit')
  return (
    <Button
      size="small"
      icon={<HistoryOutlined />}
      aria-label={t('history.open', {
        record: recordName(t, entityType, entityId),
      })}
      onClick={() => onOpen({ entityType, entityId })}
    >
      {t('history.button')}
    </Button>
  )
}

// One entry per block, so the details wrap at any width. The page is kept
// here, not in the URL: the list under the drawer owns `page`.
function HistoryEntries({ entityType, entityId }) {
  const { t } = useTranslation('audit')
  const [page, setPage] = useState(0)
  const { data, error, loading, reload } = useApi(
    () => listAuditLogs({ entityType, entityId, page, size: PAGE_SIZE }),
    [entityType, entityId, page],
  )
  if (error) return <ErrorState error={error} onRetry={reload} />
  if (!data) return <Skeleton active paragraph={{ rows: 4 }} />
  if (data.totalElements === 0) return <EmptyState message={t('empty')} />
  return (
    <>
      <ol
        className={`audit-history${loading ? ' audit-history--loading' : ''}`}
      >
        {data.content.map((e) => (
          <li key={e.id} className="audit-history__entry">
            <div className="audit-history__head">
              <strong>
                {t(`action.${e.action}`, { defaultValue: e.action })}
              </strong>
              <span className="audit-muted">
                <DateText value={e.createdAt} withTime />
              </span>
            </div>
            <div className="audit-muted">
              {e.actor?.fullName ?? t('system')}
            </div>
            <AuditDetails details={e.details} action={e.action} />
          </li>
        ))}
      </ol>
      {data.totalElements > PAGE_SIZE && (
        <Pagination
          size="small"
          style={{ marginTop: 12, textAlign: 'right' }}
          current={page + 1}
          pageSize={PAGE_SIZE}
          total={data.totalElements}
          showSizeChanger={false}
          onChange={(p) => setPage(p - 1)}
        />
      )}
    </>
  )
}

// F13: a loan's or fine's history over the list it was opened from.
// `record` is { entityType, entityId }, or null when closed.
export default function HistoryDrawer({ record, onClose }) {
  const { t } = useTranslation('audit')
  const screens = Grid.useBreakpoint()
  return (
    <Drawer
      open={Boolean(record)}
      onClose={onClose}
      placement="right"
      size={screens.sm ? 480 : '100%'}
      destroyOnHidden
      title={
        record &&
        t('history.title', {
          record: recordName(t, record.entityType, record.entityId),
        })
      }
    >
      {record && (
        <HistoryEntries
          key={`${record.entityType}-${record.entityId}`}
          entityType={record.entityType}
          entityId={record.entityId}
        />
      )}
    </Drawer>
  )
}
