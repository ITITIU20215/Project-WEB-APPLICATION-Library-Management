import { useState } from 'react'
import { Button } from 'antd'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { listFines } from '../../api/fines.js'
import DataTable from '../../components/DataTable.jsx'
import DateText from '../../components/DateText.jsx'
import MoneyText from '../../components/MoneyText.jsx'
import StatusChip from '../../components/StatusChip.jsx'
import { useAuth } from '../../context/AuthContext.jsx'
import HistoryDrawer, { HistoryButton } from '../audit/HistoryDrawer.jsx'
import RecordPaymentDialog from './RecordPaymentDialog.jsx'
import WaiveFineDialog from './WaiveFineDialog.jsx'
import '../../pages/staff/staff.css'

// F08 staff fine table: Record payment for staff, Waive for Admins, on
// UNPAID fines. `onChanged` runs after either action. Admins also get a
// History button on every fine (F13).
export default function FineTable({
  filters,
  showMember = true,
  emptyMessage,
  onChanged,
}) {
  const { t } = useTranslation('fines')
  const { role } = useAuth()
  const [paying, setPaying] = useState(null)
  const [waiving, setWaiving] = useState(null)
  const [history, setHistory] = useState(null)
  const [version, setVersion] = useState(0)

  const done = () => {
    setPaying(null)
    setWaiving(null)
    setVersion((v) => v + 1)
    onChanged?.()
  }

  const columns = [
    showMember && {
      key: 'member',
      title: t('staff.col.member'),
      render: (_, f) => (
        <Link to={`/staff/users/${f.member.id}`}>{f.member.fullName}</Link>
      ),
    },
    {
      key: 'book',
      title: t('staff.col.book'),
      render: (_, f) => (
        <div className="staff-cell">
          <Link to={`/books/${f.book.id}`}>{f.book.title}</Link>
          <span className="staff-cell__sub">
            {t('daysOverdue', { count: f.daysOverdue })} ·{' '}
            <DateText value={f.createdAt} />
          </span>
        </div>
      ),
    },
    {
      key: 'amount',
      title: t('amount'),
      align: 'right',
      render: (_, f) => <MoneyText amount={f.amount} />,
    },
    {
      key: 'paid',
      title: t('paid'),
      align: 'right',
      render: (_, f) => <MoneyText amount={f.paid} />,
    },
    {
      key: 'outstanding',
      title: t('outstanding'),
      align: 'right',
      render: (_, f) => (
        <strong className={f.outstanding > 0 ? 'staff-owed' : undefined}>
          <MoneyText amount={f.outstanding} />
        </strong>
      ),
    },
    {
      key: 'status',
      title: t('staff.col.status'),
      render: (_, f) => <StatusChip kind="fine" status={f.status} />,
    },
    {
      key: 'actions',
      title: t('staff.col.actions'),
      render: (_, f) => {
        const admin = role === 'ADMIN'
        const historyButton = admin && (
          <HistoryButton
            entityType="FINE"
            entityId={f.id}
            onOpen={setHistory}
          />
        )
        if (f.status === 'UNPAID')
          return (
            <div className="staff-actions">
              <Button size="small" type="primary" onClick={() => setPaying(f)}>
                {t('staff.pay')}
              </Button>
              {admin && (
                <Button size="small" danger onClick={() => setWaiving(f)}>
                  {t('staff.waive')}
                </Button>
              )}
              {historyButton}
            </div>
          )
        const waived = f.status === 'WAIVED' && f.waiveReason && (
          <span className="staff-cell__sub">
            {t('waived', { reason: f.waiveReason })}
          </span>
        )
        if (!historyButton) return waived || null
        return (
          <div className="staff-actions">
            {waived}
            {historyButton}
          </div>
        )
      },
    },
  ].filter(Boolean)

  return (
    <>
      <DataTable
        columns={columns}
        fetchPage={listFines}
        filters={filters}
        refreshKey={version}
        emptyMessage={emptyMessage ?? t('staff.empty')}
      />
      <RecordPaymentDialog
        fine={paying}
        onClose={() => setPaying(null)}
        onDone={done}
      />
      <WaiveFineDialog
        fine={waiving}
        onClose={() => setWaiving(null)}
        onDone={done}
      />
      <HistoryDrawer record={history} onClose={() => setHistory(null)} />
    </>
  )
}
