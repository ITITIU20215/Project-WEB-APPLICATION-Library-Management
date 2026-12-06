import { useState } from 'react'
import { Col, Row } from 'antd'
import { useTranslation } from 'react-i18next'
import { Link, useSearchParams } from 'react-router'
import { getActiveMembers } from '../../../api/reports.js'
import ContentCard from '../../../components/ContentCard.jsx'
import DataTable from '../../../components/DataTable.jsx'
import KpiCard from '../../../components/KpiCard.jsx'
import PageHeader from '../../../components/PageHeader.jsx'
import CsvButton from '../../../features/reports/CsvButton.jsx'
import PeriodPicker from '../../../features/reports/PeriodPicker.jsx'
import {
  fetchAllPages,
  periodTag,
  readPeriod,
  writePeriod,
} from '../../../features/reports/reports.js'
import { csvFileName } from '../../../utils/csv.js'
import '../../../features/reports/reports.css'

const membersPage = (params) => getActiveMembers(params).then((r) => r.members)

// F10 US-5 /staff/reports/active-members (Admin): how many members borrowed
// in the period, and who, most checkouts first.
export default function ActiveMembersReportPage() {
  const { t } = useTranslation(['reports', 'nav'])
  const [searchParams, setSearchParams] = useSearchParams()
  const period = readPeriod(searchParams)
  const [count, setCount] = useState(null)
  const col = (key) => t(`activeMembers.col.${key}`)

  // The table loads the page; the count comes with it.
  const fetchPage = (params) =>
    getActiveMembers(params).then((r) => {
      setCount(r.count)
      return r.members
    })

  const columns = [
    {
      key: 'member',
      title: col('member'),
      render: (_, r) => (
        <div className="report-cell">
          <Link to={`/staff/users/${r.member.id}`}>{r.member.fullName}</Link>
          <span className="report-cell__sub">{r.member.email}</span>
        </div>
      ),
    },
    {
      key: 'loanCount',
      title: col('loanCount'),
      dataIndex: 'loanCount',
      align: 'right',
    },
  ]

  return (
    <>
      <PageHeader
        breadcrumb={[t('nav:group.reports'), t('nav:item.reportActiveMembers')]}
        title={t('activeMembers.title')}
        subtitle={t('activeMembers.subtitle')}
        actions={
          <CsvButton
            loadRows={() => fetchAllPages(membersPage, period)}
            columns={[
              { header: col('member'), value: (r) => r.member.fullName },
              { header: col('email'), value: (r) => r.member.email },
              { header: col('loanCount'), key: 'loanCount' },
            ]}
            filename={csvFileName('active-members', periodTag(period))}
          />
        }
      />
      <div className="report-toolbar">
        <PeriodPicker
          period={period}
          onChange={(p) => {
            setCount(null)
            setSearchParams(writePeriod(searchParams, p))
          }}
        />
      </div>
      <Row gutter={[16, 16]} className="report-totals">
        <Col xs={24} sm={12} lg={6}>
          <KpiCard label={t('activeMembers.count')} value={count ?? '—'} />
        </Col>
      </Row>
      <ContentCard>
        <DataTable
          columns={columns}
          fetchPage={fetchPage}
          filters={period}
          rowKey={(r) => r.member.id}
          emptyMessage={t('activeMembers.empty')}
        />
      </ContentCard>
    </>
  )
}
