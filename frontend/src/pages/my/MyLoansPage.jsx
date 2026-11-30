import { useState } from 'react'
import { Alert, App, Button, Col, Row, Skeleton, Table, Tabs, Tag } from 'antd'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { myLoans, renewLoan } from '../../api/circulation.js'
import { myFines } from '../../api/fines.js'
import { myReservations } from '../../api/reservations.js'
import { listSettings } from '../../api/settings.js'
import ContentCard from '../../components/ContentCard.jsx'
import DataTable from '../../components/DataTable.jsx'
import DateText from '../../components/DateText.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import ErrorState from '../../components/ErrorState.jsx'
import KpiCard from '../../components/KpiCard.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import StatusChip from '../../components/StatusChip.jsx'
import {
  renewBlockReason,
  settingValue,
} from '../../features/my/memberStats.js'
import { useApi } from '../../hooks/useApi.js'
import { useTabParam } from '../../hooks/useTabParam.js'
import { useLanguage } from '../../i18n/useLanguage.js'
import { tokens } from '../../theme/tokens.js'
import { formatDate, formatMoney } from '../../utils/format.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'
import './my.css'

const ACTIVE_SIZE = 100

function BookCell({ loan }) {
  return (
    <div className="my-book-cell">
      <Link to={`/books/${loan.book.id}`}>{loan.book.title}</Link>
      <span className="my-barcode">{loan.copy.barcode}</span>
    </div>
  )
}

function useSummary() {
  return useApi(
    () =>
      Promise.all([
        listSettings(),
        myFines().catch(() => null),
        myReservations().catch(() => []),
      ]).then(([settings, fines, holds]) => ({ settings, fines, holds })),
    [],
  )
}

function KpiRow({ activeCount, summary }) {
  const { t } = useTranslation('loans')
  const { lang } = useLanguage()
  if (!summary)
    return (
      <Row gutter={[16, 16]} style={{ marginBottom: 16 }}>
        {[0, 1, 2].map((i) => (
          <Col key={i} xs={24} md={8}>
            <ContentCard style={{ marginBottom: 0 }}>
              <Skeleton active title={false} paragraph={{ rows: 2 }} />
            </ContentCard>
          </Col>
        ))}
      </Row>
    )
  const maxLoans = settingValue(summary.settings, 'loan.max.active', 5)
  const threshold = settingValue(
    summary.settings,
    'fine.block.threshold',
    50000,
  )
  const owed = summary.fines?.outstandingBalance ?? 0
  const open = summary.holds.filter(
    (h) => h.status === 'PENDING' || h.status === 'READY',
  )
  const ready = open.filter((h) => h.status === 'READY').length
  return (
    <Row gutter={[16, 16]} style={{ marginBottom: 16 }}>
      <Col xs={24} md={8}>
        <KpiCard
          label={t('kpi.loans')}
          value={`${activeCount} / ${maxLoans}`}
          progress={{ value: activeCount, max: maxLoans }}
          hint={t('kpi.loansHint', { max: maxLoans })}
        />
      </Col>
      <Col xs={24} md={8}>
        <KpiCard
          label={t('kpi.fines')}
          value={formatMoney(owed, lang)}
          progress={{ value: owed, max: threshold, warnAt: threshold * 0.7 }}
          hint={t('kpi.finesHint', { amount: formatMoney(threshold, lang) })}
          to="/my/fines"
        />
      </Col>
      <Col xs={24} md={8}>
        <KpiCard
          label={t('kpi.holds')}
          value={open.length}
          hint={
            ready ? t('kpi.holdsReady', { count: ready }) : t('kpi.holdsNone')
          }
          to="/my/reservations"
        />
      </Col>
    </Row>
  )
}

function CurrentLoans({ active, summary, onRenewed }) {
  const { t } = useTranslation(['loans', 'common'])
  const { lang } = useLanguage()
  const { message } = App.useApp()
  const errorMessage = useErrorMessage()
  const [renewing, setRenewing] = useState(null)
  const maxRenewals = settingValue(summary?.settings, 'loan.max.renewals', null)
  const blocked = summary?.fines?.blocked ?? false

  if (active.error)
    return <ErrorState error={active.error} onRetry={active.reload} />
  if (!active.data) return <Skeleton active paragraph={{ rows: 4 }} />
  const rows = active.data.content ?? []
  if (rows.length === 0)
    return (
      <EmptyState
        message={t('empty.current')}
        action={
          <Link to="/search">
            <Button type="primary">{t('common:action.findBooks')}</Button>
          </Link>
        }
      />
    )

  const onRenew = async (loan) => {
    setRenewing(loan.id)
    try {
      const next = await renewLoan(loan.id)
      message.success(t('renewed', { date: formatDate(next.dueDate, lang) }))
      onRenewed()
    } catch (err) {
      message.error(errorMessage(err))
      onRenewed()
    } finally {
      setRenewing(null)
    }
  }

  const columns = [
    {
      key: 'book',
      title: t('col.book'),
      render: (_, loan) => <BookCell loan={loan} />,
    },
    {
      key: 'checkout',
      title: t('col.checkout'),
      render: (_, loan) => <DateText value={loan.checkoutAt} />,
    },
    {
      key: 'due',
      title: t('col.due'),
      render: (_, loan) => (
        <div className="my-due">
          <DateText value={loan.dueDate} />
          {loan.overdue && (
            <Tag
              variant="filled"
              style={{
                margin: 0,
                background: tokens.status.danger.bg,
                color: tokens.status.danger.fg,
              }}
            >
              {t('daysOverdue', { count: loan.daysOverdue })}
            </Tag>
          )}
        </div>
      ),
    },
    {
      key: 'renewals',
      title: t('col.renewals'),
      render: (_, loan) =>
        maxRenewals == null
          ? loan.renewCount
          : t('renewals', { count: loan.renewCount, max: maxRenewals }),
    },
    {
      key: 'actions',
      title: t('col.actions'),
      render: (_, loan) => {
        const reason = renewBlockReason(loan, { maxRenewals, blocked })
        return (
          <div className="my-renew">
            <Button
              size="small"
              disabled={!loan.canRenew}
              loading={renewing === loan.id}
              onClick={() => onRenew(loan)}
            >
              {t('renew')}
            </Button>
            {reason && (
              <span className="my-renew__reason">
                {t(`renewBlocked.${reason}`)}
              </span>
            )}
          </div>
        )
      },
    },
  ]

  return (
    <Table
      columns={columns}
      dataSource={rows}
      rowKey="id"
      rowClassName={(loan) => (loan.overdue ? 'my-row--overdue' : '')}
      loading={active.loading}
      pagination={false}
      scroll={{ x: 'max-content' }}
    />
  )
}

const HISTORY_FILTERS = { status: 'RETURNED' }

function LoanHistory() {
  const { t } = useTranslation('loans')
  const columns = [
    {
      key: 'book',
      title: t('col.book'),
      render: (_, loan) => <BookCell loan={loan} />,
    },
    {
      key: 'checkout',
      title: t('col.checkout'),
      render: (_, loan) => <DateText value={loan.checkoutAt} />,
    },
    {
      key: 'due',
      title: t('col.due'),
      render: (_, loan) => <DateText value={loan.dueDate} />,
    },
    {
      key: 'returned',
      title: t('col.returned'),
      render: (_, loan) => <DateText value={loan.returnedAt} />,
    },
    {
      key: 'status',
      title: t('col.status'),
      render: (_, loan) => <StatusChip kind="loan" status={loan.status} />,
    },
  ]
  return (
    <DataTable
      columns={columns}
      fetchPage={myLoans}
      filters={HISTORY_FILTERS}
      emptyMessage={t('empty.history')}
    />
  )
}

// F06 /my/loans: KPIs, overdue banner, Current / History tabs, renew.
export default function MyLoansPage() {
  const { t } = useTranslation(['loans', 'nav'])
  const [tab, setTab] = useTabParam('current')
  const active = useApi(
    () => myLoans({ status: 'ACTIVE', size: ACTIVE_SIZE }),
    [],
  )
  const summary = useSummary()
  const rows = active.data?.content ?? []
  const overdue = rows.filter((l) => l.overdue).length

  const reloadAll = () => {
    active.reload()
    summary.reload()
  }

  return (
    <>
      <PageHeader
        breadcrumb={[t('nav:group.mine'), t('nav:item.myLoans')]}
        title={t('title')}
        subtitle={t('subtitle')}
      />
      <KpiRow
        activeCount={active.data ? rows.length : 0}
        summary={active.data ? summary.data : null}
      />
      {overdue > 0 && (
        <Alert
          type="error"
          showIcon
          title={t('overdueAlert', { count: overdue })}
          style={{ marginBottom: 16 }}
        />
      )}
      <ContentCard>
        <Tabs
          activeKey={tab}
          onChange={setTab}
          items={[
            {
              key: 'current',
              label: t('tab.current'),
              children: (
                <CurrentLoans
                  active={active}
                  summary={summary.data}
                  onRenewed={reloadAll}
                />
              ),
            },
            {
              key: 'history',
              label: t('tab.history'),
              children: <LoanHistory />,
            },
          ]}
        />
      </ContentCard>
    </>
  )
}
