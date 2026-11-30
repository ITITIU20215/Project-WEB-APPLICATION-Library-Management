import { Pagination, Skeleton, Table } from 'antd'
import { useSearchParams } from 'react-router'
import { useApi } from '../hooks/useApi.js'
import { readPageParams, writePageParams } from '../hooks/pageParams.js'
import EmptyState from './EmptyState.jsx'
import ErrorState from './ErrorState.jsx'

export default function DataTable({
  columns,
  fetchPage,
  filters = {},
  rowKey = 'id',
  rowClassName,
  emptyMessage,
  emptyAction,
  expandable,
  refreshKey,
}) {
  const [searchParams, setSearchParams] = useSearchParams()
  const { page, size } = readPageParams(searchParams)
  // refreshKey: change it to fetch the same page again (after an action).
  const { data, error, loading, reload } = useApi(
    () => fetchPage({ page, size, ...filters }),
    [page, size, filters, refreshKey],
  )

  if (error) return <ErrorState error={error} onRetry={reload} />
  if (!data) return <Skeleton active paragraph={{ rows: 6 }} />

  const rows = data.content ?? []
  if (rows.length === 0 && !loading && data.totalElements === 0) {
    return <EmptyState message={emptyMessage} action={emptyAction} />
  }

  return (
    <>
      <Table
        columns={columns}
        dataSource={rows}
        rowKey={rowKey}
        rowClassName={rowClassName}
        expandable={expandable}
        loading={loading}
        pagination={false}
        scroll={{ x: 'max-content' }}
      />
      <Pagination
        style={{ marginTop: 12, textAlign: 'right' }}
        current={page + 1}
        pageSize={size}
        total={data.totalElements}
        showSizeChanger
        onChange={(p, s) =>
          setSearchParams(
            writePageParams(searchParams, {
              page: s !== size ? 0 : p - 1,
              size: s,
            }),
          )
        }
      />
    </>
  )
}
