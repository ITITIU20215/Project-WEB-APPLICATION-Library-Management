import { Button, Input, Select } from 'antd'
import { PlusOutlined } from '@ant-design/icons'
import { useTranslation } from 'react-i18next'
import { Link, useSearchParams } from 'react-router'
import { searchUsers } from '../../api/users.js'
import ContentCard from '../../components/ContentCard.jsx'
import DataTable from '../../components/DataTable.jsx'
import DateText from '../../components/DateText.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import StatusChip from '../../components/StatusChip.jsx'
import { useAuth } from '../../context/AuthContext.jsx'
import { readFilters, writeFilterParam } from '../../hooks/pageParams.js'
import { ROLES } from '../../routes/access.js'
import './staff.css'

const STATUSES = ['ACTIVE', 'DEACTIVATED']
const FILTERS = { strings: ['q', 'role', 'status'] }

// F02 /staff/users: search, role (Admin) and status filters, paged.
export default function UserListPage() {
  const { t } = useTranslation(['users', 'nav', 'common'])
  const { role } = useAuth()
  const isAdmin = role === 'ADMIN'
  const [searchParams, setSearchParams] = useSearchParams()
  const filters = readFilters(searchParams, FILTERS)
  if (!isAdmin) delete filters.role
  const set = (key, value) =>
    setSearchParams(writeFilterParam(searchParams, key, value))

  const columns = [
    {
      key: 'name',
      title: t('col.name'),
      render: (_, u) => <Link to={`/staff/users/${u.id}`}>{u.fullName}</Link>,
    },
    { key: 'email', title: t('col.email'), dataIndex: 'email' },
    {
      key: 'phone',
      title: t('col.phone'),
      render: (_, u) => u.phone ?? '—',
    },
    isAdmin && {
      key: 'role',
      title: t('col.role'),
      render: (_, u) => t(`nav:role.${u.role}`),
    },
    {
      key: 'status',
      title: t('col.status'),
      render: (_, u) => <StatusChip kind="user" status={u.status} />,
    },
    {
      key: 'created',
      title: t('col.created'),
      render: (_, u) => <DateText value={u.createdAt} />,
    },
  ].filter(Boolean)

  return (
    <>
      <PageHeader
        breadcrumb={[t('nav:group.manage'), t('nav:item.users')]}
        title={t('nav:item.users')}
        subtitle={isAdmin ? t('list.subtitleAdmin') : t('list.subtitle')}
        actions={
          isAdmin && (
            <Link to="/staff/users/new">
              <Button type="primary" icon={<PlusOutlined />}>
                {t('nav:item.createStaff')}
              </Button>
            </Link>
          )
        }
      />
      <ContentCard>
        <div className="filter-bar">
          <Input.Search
            key={filters.q ?? ''}
            allowClear
            className="filter-bar__wide"
            defaultValue={filters.q}
            placeholder={t('list.search')}
            aria-label={t('list.search')}
            onSearch={(v) => set('q', v.trim())}
          />
          {isAdmin && (
            <Select
              allowClear
              placeholder={t('list.filterRole')}
              aria-label={t('list.filterRole')}
              value={filters.role}
              onChange={(v) => set('role', v)}
              options={ROLES.map((r) => ({
                value: r,
                label: t(`nav:role.${r}`),
              }))}
            />
          )}
          <Select
            allowClear
            placeholder={t('list.filterStatus')}
            aria-label={t('list.filterStatus')}
            value={filters.status}
            onChange={(v) => set('status', v)}
            options={STATUSES.map((s) => ({
              value: s,
              label: t(`common:status.user.${s}`),
            }))}
          />
        </div>
        <DataTable
          columns={columns}
          fetchPage={searchUsers}
          filters={filters}
          emptyMessage={t('list.empty')}
        />
      </ContentCard>
    </>
  )
}
