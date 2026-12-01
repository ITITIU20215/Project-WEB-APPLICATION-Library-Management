import { Tag } from 'antd'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { listLoans } from '../../api/circulation.js'
import DataTable from '../../components/DataTable.jsx'
import DateText from '../../components/DateText.jsx'
import StatusChip from '../../components/StatusChip.jsx'
import { tokens } from '../../theme/tokens.js'
import '../../pages/staff/staff.css'

// F06 staff loan table (GET /loans); overdue rows are tinted.
export default function LoanTable({
  filters,
  showMember = true,
  emptyMessage,
}) {
  const { t } = useTranslation('loans')

  const columns = [
    {
      key: 'book',
      title: t('col.book'),
      render: (_, l) => (
        <div className="staff-cell">
          <Link to={`/books/${l.book.id}`}>{l.book.title}</Link>
          <span className="staff-cell__sub staff-barcode">
            {l.copy.barcode}
          </span>
        </div>
      ),
    },
    showMember && {
      key: 'member',
      title: t('staff.col.member'),
      render: (_, l) => (
        <div className="staff-cell">
          <Link to={`/staff/users/${l.member.id}`}>{l.member.fullName}</Link>
          <span className="staff-cell__sub">{l.member.email}</span>
        </div>
      ),
    },
    {
      key: 'checkout',
      title: t('col.checkout'),
      render: (_, l) => <DateText value={l.checkoutAt} />,
    },
    {
      key: 'due',
      title: t('col.due'),
      render: (_, l) => (
        <div className="staff-cell staff-nowrap">
          <DateText value={l.dueDate} />
          {l.overdue && (
            <Tag
              variant="filled"
              style={{
                margin: 0,
                alignSelf: 'flex-start',
                background: tokens.status.danger.bg,
                color: tokens.status.danger.fg,
              }}
            >
              {t('daysOverdue', { count: l.daysOverdue })}
            </Tag>
          )}
        </div>
      ),
    },
    {
      key: 'returned',
      title: t('col.returned'),
      render: (_, l) => <DateText value={l.returnedAt} />,
    },
    {
      key: 'renewals',
      title: t('col.renewals'),
      align: 'right',
      render: (_, l) => l.renewCount,
    },
    {
      key: 'status',
      title: t('col.status'),
      render: (_, l) => (
        <StatusChip kind="loan" status={l.overdue ? 'OVERDUE' : l.status} />
      ),
    },
  ].filter(Boolean)

  return (
    <DataTable
      columns={columns}
      fetchPage={listLoans}
      filters={filters}
      rowClassName={(l) => (l.overdue ? 'staff-row--overdue' : '')}
      emptyMessage={emptyMessage ?? t('staff.empty')}
    />
  )
}
