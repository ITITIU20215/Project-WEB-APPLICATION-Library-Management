import { DatePicker, InputNumber, Select } from 'antd'
import dayjs from 'dayjs'
import { useTranslation } from 'react-i18next'
import { useSearchParams } from 'react-router'
import { listAuditLogs } from '../../api/audit.js'
import ContentCard from '../../components/ContentCard.jsx'
import DataTable from '../../components/DataTable.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import AuditDetails from '../../features/audit/AuditDetails.jsx'
import {
  AUDIT_ACTIONS,
  AUDIT_ENTITY_TYPES,
  detailRows,
  readAuditFilters,
} from '../../features/audit/auditView.js'
import { useAuditColumns } from '../../features/audit/useAuditColumns.jsx'
import MemberSelect from '../../features/users/MemberSelect.jsx'
import { writeFilterParam } from '../../hooks/pageParams.js'
import { useLanguage } from '../../i18n/useLanguage.js'
import './staff.css'

const ISO_DAY = 'YYYY-MM-DD'

// F13 /staff/audit (Admin): the whole log, filtered by actor, action, record
// and date range; a row expands to show its details.
export default function AuditLogPage() {
  const { t } = useTranslation(['audit', 'nav'])
  const { lang } = useLanguage()
  const [searchParams, setSearchParams] = useSearchParams()
  const filters = readAuditFilters(searchParams)
  const columns = useAuditColumns({ withRecord: true, withDetails: false })
  const set = (key, value) =>
    setSearchParams(writeFilterParam(searchParams, key, value))

  const setRecordType = (type) => {
    // An id only means something together with its record type.
    let next = writeFilterParam(searchParams, 'entityType', type)
    if (!type) next = writeFilterParam(next, 'entityId', null)
    setSearchParams(next)
  }
  const setEntityId = (value) => {
    const id = Number(value)
    set('entityId', Number.isInteger(id) && id > 0 ? id : null)
  }
  const setDates = (range) => {
    let next = writeFilterParam(
      searchParams,
      'from',
      range?.[0]?.format(ISO_DAY),
    )
    next = writeFilterParam(next, 'to', range?.[1]?.format(ISO_DAY))
    setSearchParams(next)
  }

  return (
    <>
      <PageHeader
        breadcrumb={[t('nav:group.system'), t('nav:item.auditLog')]}
        title={t('page.title')}
        subtitle={t('page.subtitle')}
      />
      <ContentCard>
        <div className="filter-bar">
          <MemberSelect
            role={null}
            value={filters.actorId}
            onChange={(id) => set('actorId', id)}
            placeholder={t('filter.actor')}
          />
          <Select
            allowClear
            showSearch={{ optionFilterProp: 'label' }}
            className="filter-bar__wide"
            placeholder={t('filter.action')}
            aria-label={t('filter.action')}
            value={filters.action}
            onChange={(v) => set('action', v)}
            options={AUDIT_ACTIONS.map((a) => ({
              value: a,
              label: t(`action.${a}`),
            }))}
          />
          <Select
            allowClear
            placeholder={t('filter.entityType')}
            aria-label={t('filter.entityType')}
            value={filters.entityType}
            onChange={setRecordType}
            options={AUDIT_ENTITY_TYPES.map((type) => ({
              value: type,
              label: t(`entityType.${type}`),
            }))}
          />
          <InputNumber
            // Remount when the URL changes, so the box shows the URL's id.
            key={filters.entityId ?? 'none'}
            min={1}
            precision={0}
            controls={false}
            disabled={!filters.entityType || filters.entityType === 'SETTING'}
            placeholder={t('filter.entityId')}
            aria-label={t('filter.entityId')}
            defaultValue={filters.entityId}
            onBlur={(e) => setEntityId(e.target.value)}
            onPressEnter={(e) => setEntityId(e.target.value)}
          />
          <DatePicker.RangePicker
            allowEmpty={[true, true]}
            format={lang === 'vi' ? 'DD/MM/YYYY' : 'D MMM YYYY'}
            aria-label={t('filter.dates')}
            placeholder={[t('filter.from'), t('filter.to')]}
            value={[
              filters.from ? dayjs(filters.from) : null,
              filters.to ? dayjs(filters.to) : null,
            ]}
            onChange={setDates}
          />
        </div>
        <DataTable
          columns={columns}
          fetchPage={listAuditLogs}
          filters={filters}
          emptyMessage={t('emptyLog')}
          expandable={{
            // A fixed expand column makes the expanded row as wide as the
            // visible table, not the scrolled width, so on a phone the
            // details wrap instead of running off screen.
            fixed: 'left',
            expandedRowRender: (e) => (
              <AuditDetails details={e.details} action={e.action} />
            ),
            rowExpandable: (e) => detailRows(e.details, e.action).length > 0,
          }}
        />
      </ContentCard>
    </>
  )
}
