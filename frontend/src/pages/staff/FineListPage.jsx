import { Select } from 'antd'
import { useTranslation } from 'react-i18next'
import { useSearchParams } from 'react-router'
import ContentCard from '../../components/ContentCard.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import FineTable from '../../features/fines/FineTable.jsx'
import MemberSelect from '../../features/users/MemberSelect.jsx'
import { readFilters, writeFilterParam } from '../../hooks/pageParams.js'
import './staff.css'

const STATUSES = ['UNPAID', 'PAID', 'WAIVED']
const FILTERS = { strings: ['status'], ids: ['memberId'] }

// F08 /staff/fines: filters; Record payment for staff, Waive for Admins.
export default function FineListPage() {
  const { t } = useTranslation(['fines', 'nav', 'common'])
  const [searchParams, setSearchParams] = useSearchParams()
  const filters = readFilters(searchParams, FILTERS)
  const set = (key, value) =>
    setSearchParams(writeFilterParam(searchParams, key, value))

  return (
    <>
      <PageHeader
        breadcrumb={[t('nav:group.manage'), t('nav:item.fines')]}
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
              label: t(`common:status.fine.${s}`),
            }))}
          />
          <MemberSelect
            value={filters.memberId}
            onChange={(id) => set('memberId', id)}
            placeholder={t('staff.filter.member')}
          />
        </div>
        <FineTable filters={filters} />
      </ContentCard>
    </>
  )
}
