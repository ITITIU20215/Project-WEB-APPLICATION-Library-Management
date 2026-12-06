import { useState } from 'react'
import { Alert, App, Button, Descriptions, Skeleton, Tabs, Tag } from 'antd'
import { UserSwitchOutlined } from '@ant-design/icons'
import { useTranslation } from 'react-i18next'
import { Link, useParams } from 'react-router'
import { listReservations } from '../../api/reservations.js'
import { changeStatus, getUser } from '../../api/users.js'
import { useConfirmDialog } from '../../components/ConfirmDialog.jsx'
import ContentCard from '../../components/ContentCard.jsx'
import DataTable from '../../components/DataTable.jsx'
import DateText from '../../components/DateText.jsx'
import ErrorState from '../../components/ErrorState.jsx'
import MoneyText from '../../components/MoneyText.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import StatusChip from '../../components/StatusChip.jsx'
import { useAuth } from '../../context/AuthContext.jsx'
import HistoryTab from '../../features/audit/HistoryTab.jsx'
import FineTable from '../../features/fines/FineTable.jsx'
import LoanTable from '../../features/loans/LoanTable.jsx'
import ChangeRoleDialog from '../../features/users/ChangeRoleDialog.jsx'
import { canChangeRole } from '../../features/users/roles.js'
import { useApi } from '../../hooks/useApi.js'
import { useTabParam } from '../../hooks/useTabParam.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'
import './staff.css'

function HoldTable({ memberId }) {
  const { t } = useTranslation(['users', 'desk'])
  const columns = [
    {
      key: 'book',
      title: t('desk:holds.col.book'),
      render: (_, r) => <Link to={`/books/${r.book.id}`}>{r.book.title}</Link>,
    },
    {
      key: 'status',
      title: t('users:col.status'),
      render: (_, r) => <StatusChip kind="reservation" status={r.status} />,
    },
    {
      key: 'placed',
      title: t('desk:holds.col.placed'),
      render: (_, r) => <DateText value={r.createdAt} />,
    },
    {
      key: 'expires',
      title: t('desk:holds.col.expires'),
      render: (_, r) =>
        r.status === 'PENDING' && r.queuePosition ? (
          `#${r.queuePosition}`
        ) : (
          <DateText value={r.expiresAt} />
        ),
    },
  ]
  return (
    <DataTable
      columns={columns}
      fetchPage={listReservations}
      filters={{ memberId }}
      emptyMessage={t('users:detail.empty.holds')}
    />
  )
}

function UserSummary({ user }) {
  const { t } = useTranslation(['users', 'nav'])
  const member = user.role === 'MEMBER'
  return (
    <ContentCard>
      <div className="user-head">
        <Tag style={{ margin: 0 }}>{t(`nav:role.${user.role}`)}</Tag>
        <StatusChip kind="user" status={user.status} />
      </div>
      {member && (
        <dl className="user-stats">
          <div>
            <dt>{t('detail.loans')}</dt>
            <dd>{user.activeLoanCount}</dd>
          </div>
          <div>
            <dt>{t('detail.holds')}</dt>
            <dd>{user.pendingReservationCount}</dd>
          </div>
          <div>
            <dt>{t('detail.fines')}</dt>
            <dd
              className={user.outstandingFines > 0 ? 'staff-owed' : undefined}
            >
              <MoneyText amount={user.outstandingFines} />
            </dd>
          </div>
        </dl>
      )}
    </ContentCard>
  )
}

function Profile({ user }) {
  const { t } = useTranslation(['users', 'nav'])
  return (
    <>
      {user.mustChangePassword && (
        <Alert
          type="info"
          showIcon
          title={t('detail.mustChangePassword')}
          style={{ marginBottom: 12 }}
        />
      )}
      <Descriptions
        column={1}
        size="small"
        items={[
          { key: 'name', label: t('col.name'), children: user.fullName },
          { key: 'email', label: t('col.email'), children: user.email },
          { key: 'phone', label: t('col.phone'), children: user.phone ?? '—' },
          {
            key: 'role',
            label: t('col.role'),
            children: t(`nav:role.${user.role}`),
          },
          {
            key: 'status',
            label: t('col.status'),
            children: <StatusChip kind="user" status={user.status} />,
          },
          {
            key: 'created',
            label: t('col.created'),
            children: <DateText value={user.createdAt} withTime />,
          },
        ]}
      />
    </>
  )
}

// F02 /staff/users/:id: profile, counts, tabs, deactivate / reactivate, and
// change role (Admin).
export default function UserDetailPage() {
  const { id } = useParams()
  const { t } = useTranslation(['users', 'nav'])
  const { user: me, role } = useAuth()
  const { message } = App.useApp()
  const confirm = useConfirmDialog()
  const errorMessage = useErrorMessage()
  const [tab, setTab] = useTabParam('profile')
  const [changingRole, setChangingRole] = useState(false)
  const detail = useApi(() => getUser(id), [id])
  const user = detail.data

  const breadcrumb = [
    t('nav:group.manage'),
    <Link key="users" to="/staff/users">
      {t('nav:item.users')}
    </Link>,
  ]

  if (detail.error)
    return (
      <>
        <PageHeader breadcrumb={breadcrumb} title={t('nav:item.users')} />
        <ErrorState error={detail.error} onRetry={detail.reload} />
      </>
    )
  if (!user || String(user.id) !== String(id))
    return (
      <>
        <PageHeader breadcrumb={breadcrumb} title={t('nav:item.users')} />
        <ContentCard>
          <Skeleton active paragraph={{ rows: 3 }} />
        </ContentCard>
      </>
    )

  const isSelf = me?.id === user.id
  const deactivating = user.status === 'ACTIVE'
  const onToggleStatus = () =>
    confirm({
      title: t(
        deactivating ? 'detail.deactivateTitle' : 'detail.reactivateTitle',
        {
          name: user.fullName,
        },
      ),
      content: deactivating ? (
        <>
          <p>{t('detail.deactivateBody')}</p>
          {user.activeLoanCount > 0 && (
            <Alert
              type="warning"
              showIcon
              title={t('detail.deactivateLoans', {
                count: user.activeLoanCount,
              })}
            />
          )}
        </>
      ) : (
        t('detail.reactivateBody')
      ),
      okText: t(deactivating ? 'detail.deactivate' : 'detail.reactivate'),
      okButtonProps: { danger: deactivating },
      onOk: async () => {
        try {
          await changeStatus(user.id, deactivating ? 'DEACTIVATED' : 'ACTIVE')
          message.success(
            t(deactivating ? 'detail.deactivated' : 'detail.reactivated', {
              name: user.fullName,
            }),
          )
          detail.reload()
        } catch (err) {
          message.error(errorMessage(err))
        }
      },
    })

  const member = user.role === 'MEMBER'
  const items = [
    {
      key: 'profile',
      label: t('detail.tab.profile'),
      children: <Profile user={user} />,
    },
    member && {
      key: 'loans',
      label: t('detail.tab.loans'),
      children: (
        <LoanTable
          filters={{ memberId: user.id }}
          showMember={false}
          emptyMessage={t('detail.empty.loans')}
        />
      ),
    },
    member && {
      key: 'holds',
      label: t('detail.tab.holds'),
      children: <HoldTable memberId={user.id} />,
    },
    member && {
      key: 'fines',
      label: t('detail.tab.fines'),
      children: (
        <FineTable
          filters={{ memberId: user.id }}
          showMember={false}
          emptyMessage={t('detail.empty.fines')}
          onChanged={detail.reload}
        />
      ),
    },
    role === 'ADMIN' && {
      key: 'history',
      label: t('detail.tab.history'),
      children: <HistoryTab entityType="USER" entityId={user.id} />,
    },
  ].filter(Boolean)
  const activeKey = items.some((i) => i.key === tab) ? tab : 'profile'

  return (
    <>
      <PageHeader
        breadcrumb={[...breadcrumb, user.fullName]}
        title={user.fullName}
        subtitle={isSelf ? t('detail.self') : user.email}
        actions={
          !isSelf && (
            <>
              {canChangeRole(role, me?.id, user) && (
                <Button
                  icon={<UserSwitchOutlined />}
                  onClick={() => setChangingRole(true)}
                >
                  {t('role.open')}
                </Button>
              )}
              <Button danger={deactivating} onClick={onToggleStatus}>
                {t(deactivating ? 'detail.deactivate' : 'detail.reactivate')}
              </Button>
            </>
          )
        }
      />
      {changingRole && (
        <ChangeRoleDialog
          user={user}
          onClose={() => setChangingRole(false)}
          onChanged={() => {
            setChangingRole(false)
            detail.reload()
          }}
        />
      )}
      <UserSummary user={user} />
      <ContentCard>
        <Tabs
          activeKey={activeKey}
          onChange={setTab}
          destroyOnHidden
          items={items}
        />
      </ContentCard>
    </>
  )
}
