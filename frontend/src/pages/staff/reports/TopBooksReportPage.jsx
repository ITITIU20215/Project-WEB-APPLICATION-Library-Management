import { Select, Skeleton, Table } from 'antd'
import { useTranslation } from 'react-i18next'
import { Link, useSearchParams } from 'react-router'
import { getTopBooks } from '../../../api/reports.js'
import ContentCard from '../../../components/ContentCard.jsx'
import EmptyState from '../../../components/EmptyState.jsx'
import ErrorState from '../../../components/ErrorState.jsx'
import PageHeader from '../../../components/PageHeader.jsx'
import CsvButton from '../../../features/reports/CsvButton.jsx'
import PeriodPicker from '../../../features/reports/PeriodPicker.jsx'
import {
  periodTag,
  readPeriod,
  writePeriod,
} from '../../../features/reports/reports.js'
import { useApi } from '../../../hooks/useApi.js'
import { csvFileName } from '../../../utils/csv.js'
import '../../../features/reports/reports.css'

const LIMITS = [10, 20, 50]
const DEFAULT_LIMIT = 10

const readLimit = (searchParams) => {
  const n = Number(searchParams.get('limit'))
  return LIMITS.includes(n) ? n : DEFAULT_LIMIT
}

// F10 US-4 /staff/reports/top-books (Admin): the most borrowed books in a
// month or a date range.
export default function TopBooksReportPage() {
  const { t } = useTranslation(['reports', 'nav'])
  const [searchParams, setSearchParams] = useSearchParams()
  const period = readPeriod(searchParams)
  const limit = readLimit(searchParams)
  const { data, error, loading, reload } = useApi(
    () => getTopBooks({ ...period, limit }),
    [period, limit],
  )

  const setLimit = (n) => {
    const next = new URLSearchParams(searchParams)
    if (n === DEFAULT_LIMIT) next.delete('limit')
    else next.set('limit', String(n))
    setSearchParams(next)
  }
  const col = (key) => t(`topBooks.col.${key}`)

  const columns = [
    {
      key: 'rank',
      title: col('rank'),
      dataIndex: 'rank',
      width: 80,
      align: 'right',
    },
    {
      key: 'book',
      title: col('book'),
      render: (_, r) => <Link to={`/books/${r.book.id}`}>{r.book.title}</Link>,
    },
    {
      key: 'loanCount',
      title: col('loanCount'),
      dataIndex: 'loanCount',
      align: 'right',
    },
  ]

  let body
  if (error) body = <ErrorState error={error} onRetry={reload} />
  else if (!data) body = <Skeleton active paragraph={{ rows: 6 }} />
  else if (data.length === 0 && !loading)
    body = <EmptyState message={t('topBooks.empty')} />
  else
    body = (
      <Table
        columns={columns}
        dataSource={data}
        rowKey={(r) => r.book.id}
        loading={loading}
        pagination={false}
        scroll={{ x: 'max-content' }}
      />
    )

  return (
    <>
      <PageHeader
        breadcrumb={[t('nav:group.reports'), t('nav:item.reportTopBooks')]}
        title={t('topBooks.title')}
        subtitle={t('topBooks.subtitle')}
        actions={
          <CsvButton
            disabled={!data}
            loadRows={async () => data}
            columns={[
              { header: col('rank'), key: 'rank' },
              { header: col('book'), value: (r) => r.book.title },
              { header: col('loanCount'), key: 'loanCount' },
            ]}
            filename={csvFileName('top-books', periodTag(period))}
          />
        }
      />
      <div className="report-toolbar">
        <PeriodPicker
          period={period}
          onChange={(p) => setSearchParams(writePeriod(searchParams, p))}
        />
        <Select
          aria-label={t('topBooks.limitLabel')}
          value={limit}
          onChange={setLimit}
          style={{ width: 120 }}
          options={LIMITS.map((n) => ({
            value: n,
            label: t('topBooks.limit', { count: n }),
          }))}
        />
      </div>
      <ContentCard>{body}</ContentCard>
    </>
  )
}
