import { Checkbox, Select } from 'antd'
import { useTranslation } from 'react-i18next'
import { useSearchParams } from 'react-router'
import ContentCard from '../../components/ContentCard.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import LoanTable from '../../features/loans/LoanTable.jsx'
import MemberSelect from '../../features/users/MemberSelect.jsx'
import { readFilters, writeFilterParam } from '../../hooks/pageParams.js'
import './staff.css'

const STATUSES = ['ACTIVE', 'RETURNED']
const FILTERS = { strings: ['status'], ids: ['memberId'], flags: ['overdue'] }

// F06 /staff/loans: every loan, filtered by status, overdue and member.
export default function LoanListPage() {
  const { t } = useTranslation(['loans', 'nav', 'common'])
  const [searchParams, setSearchParams] = useSearchParams()
  const filters = readFilters(searchParams, FILTERS)
  const set = (key, value) =>
    setSearchParams(writeFilterParam(searchParams, key, value))

  return (
    <>
      <PageHeader
        breadcrumb={[t('nav:group.manage'), t('nav:item.loans')]}
        title={t('staff.title')}
        subtitle={t('staff.subtitle')}
      />
      <ContentCard>
        <div className="filter-bar">
          <Select
            allowClear
            placeholder={t('staff.filter.status')}
            aria-label={t('staff.filter.status')}
            value={filters.status}
            onChange={(v) => set('status', v)}
            options={STATUSES.map((s) => ({
              value: s,
              label: t(`common:status.loan.${s}`),
            }))}
          />
          <MemberSelect
            value={filters.memberId}
            onChange={(id) => set('memberId', id)}
            placeholder={t('staff.filter.member')}
          />
          <Checkbox
            checked={Boolean(filters.overdue)}
            onChange={(e) => set('overdue', e.target.checked)}
          >
            {t('staff.filter.overdue')}
          </Checkbox>
        </div>
        <LoanTable filters={filters} />
      </ContentCard>
    </>
  )
}
