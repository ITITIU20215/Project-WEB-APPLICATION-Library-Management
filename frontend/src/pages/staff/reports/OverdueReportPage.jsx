import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { getOverdue } from '../../../api/reports.js'
import ContentCard from '../../../components/ContentCard.jsx'
import DataTable from '../../../components/DataTable.jsx'
import DateText from '../../../components/DateText.jsx'
import MoneyText from '../../../components/MoneyText.jsx'
import PageHeader from '../../../components/PageHeader.jsx'
import CsvButton from '../../../features/reports/CsvButton.jsx'
import { fetchAllPages } from '../../../features/reports/reports.js'
import { csvFileName } from '../../../utils/csv.js'
import { libraryToday } from '../../../utils/format.js'
import '../../../features/reports/reports.css'

// F10 US-2 /staff/reports/overdue (Librarian, Admin): who to call, longest
// overdue first, with an estimated fine.
export default function OverdueReportPage() {
  const { t } = useTranslation(['reports', 'nav'])
  const col = (key) => t(`overdue.col.${key}`)

  const columns = [
    {
      key: 'member',
      title: col('member'),
      render: (_, r) => (
        <div className="report-cell">
          <Link to={`/staff/users/${r.member.id}`}>{r.member.fullName}</Link>
          <a className="report-cell__sub" href={`mailto:${r.member.email}`}>
            {r.member.email}
          </a>
          {r.member.phone && (
            <a className="report-cell__sub" href={`tel:${r.member.phone}`}>
              {r.member.phone}
            </a>
          )}
        </div>
      ),
    },
    {
      key: 'book',
      title: col('book'),
      render: (_, r) => (
        <div className="report-cell">
          <Link to={`/books/${r.book.id}`}>{r.book.title}</Link>
          <span className="report-cell__sub report-num">{r.barcode}</span>
        </div>
      ),
    },
    {
      key: 'dueDate',
      title: col('dueDate'),
      render: (_, r) => <DateText value={r.dueDate} />,
    },
    {
      key: 'daysOverdue',
      title: col('daysOverdue'),
      align: 'right',
      render: (_, r) => (
        <span className="report-overdue-days report-num">
          {t('overdue.days', { count: r.daysOverdue })}
        </span>
      ),
    },
    {
      key: 'estimatedFine',
      title: col('estimatedFine'),
      align: 'right',
      render: (_, r) => <MoneyText amount={r.estimatedFine} />,
    },
  ]

  const csvColumns = [
    { header: col('member'), value: (r) => r.member.fullName },
    { header: col('email'), value: (r) => r.member.email },
    { header: col('phone'), value: (r) => r.member.phone },
    { header: col('book'), value: (r) => r.book.title },
    { header: col('barcode'), key: 'barcode' },
    { header: col('dueDate'), key: 'dueDate' },
    { header: col('daysOverdue'), key: 'daysOverdue' },
    { header: col('estimatedFine'), key: 'estimatedFine' },
  ]

  return (
    <>
      <PageHeader
        breadcrumb={[t('nav:group.reports'), t('nav:item.reportOverdue')]}
        title={t('overdue.title')}
        subtitle={t('overdue.subtitle')}
        actions={
          <CsvButton
            loadRows={() => fetchAllPages(getOverdue)}
            columns={csvColumns}
            filename={csvFileName('overdue', libraryToday())}
          />
        }
      />
      <ContentCard>
        <DataTable
          columns={columns}
          fetchPage={getOverdue}
          rowKey="loanId"
          emptyMessage={t('overdue.empty')}
        />
      </ContentCard>
    </>
  )
}
