import { App, Button, Skeleton, Tabs } from 'antd'
import { CheckCircleOutlined } from '@ant-design/icons'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { cancelReservation, myReservations } from '../../api/reservations.js'
import { useConfirmDialog } from '../../components/ConfirmDialog.jsx'
import ContentCard from '../../components/ContentCard.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import ErrorState from '../../components/ErrorState.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import StatusChip from '../../components/StatusChip.jsx'
import { splitHolds } from '../../features/my/memberStats.js'
import { useApi } from '../../hooks/useApi.js'
import { useTabParam } from '../../hooks/useTabParam.js'
import { useLanguage } from '../../i18n/useLanguage.js'
import { formatDate } from '../../utils/format.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'
import './my.css'

function HoldCard({ hold, onCancel }) {
  const { t } = useTranslation('holds')
  const { lang } = useLanguage()
  const ready = hold.status === 'READY'
  const open = ready || hold.status === 'PENDING'
  return (
    <li className={`hold-card${ready ? ' hold-card--ready' : ''}`}>
      <div className="hold-card__body">
        <Link to={`/books/${hold.book.id}`} className="hold-card__title">
          {hold.book.title}
        </Link>
        {ready ? (
          <>
            <span className="hold-card__ready">
              <CheckCircleOutlined aria-hidden="true" />{' '}
              {t('readyUntil', { date: formatDate(hold.expiresAt, lang) })}
            </span>
            {hold.copy && (
              <span className="hold-card__meta">
                {t('copyBarcode')}:{' '}
                <span className="my-barcode">{hold.copy.barcode}</span>
              </span>
            )}
            <span className="hold-card__meta">{t('readyHint')}</span>
          </>
        ) : (
          <span className="hold-card__meta">
            {hold.status === 'PENDING' &&
              `${t('position', { position: hold.queuePosition })} · `}
            {t('placedOn', { date: formatDate(hold.createdAt, lang) })}
          </span>
        )}
      </div>
      {open ? (
        <Button danger onClick={() => onCancel(hold)}>
          {t('cancel')}
        </Button>
      ) : (
        <StatusChip kind="reservation" status={hold.status} />
      )}
    </li>
  )
}

// F07 /my/reservations: Open / Past tabs; READY holds are highlighted.
export default function MyReservationsPage() {
  const { t } = useTranslation(['holds', 'nav', 'common'])
  const { message } = App.useApp()
  const errorMessage = useErrorMessage()
  const confirm = useConfirmDialog()
  const [tab, setTab] = useTabParam('open')
  const { data, error, reload } = useApi(() => myReservations(), [])
  const { open, past } = splitHolds(data)

  const onCancel = (hold) =>
    confirm({
      title: t('cancelConfirm', { title: hold.book.title }),
      content: hold.status === 'READY' ? t('cancelReady') : undefined,
      okText: t('cancel'),
      okButtonProps: { danger: true },
      onOk: async () => {
        try {
          await cancelReservation(hold.id)
          message.success(t('cancelled'))
        } catch (err) {
          message.error(errorMessage(err))
        }
        reload()
      },
    })

  const list = (holds, emptyKey) => {
    if (error) return <ErrorState error={error} onRetry={reload} />
    if (!data) return <Skeleton active paragraph={{ rows: 4 }} />
    if (holds.length === 0)
      return (
        <EmptyState
          message={t(emptyKey)}
          action={
            emptyKey === 'empty.open' ? (
              <Link to="/search">
                <Button type="primary">{t('common:action.findBooks')}</Button>
              </Link>
            ) : null
          }
        />
      )
    return (
      <ul className="hold-list">
        {holds.map((h) => (
          <HoldCard key={h.id} hold={h} onCancel={onCancel} />
        ))}
      </ul>
    )
  }

  return (
    <>
      <PageHeader
        breadcrumb={[t('nav:group.mine'), t('nav:item.myReservations')]}
        title={t('title')}
        subtitle={t('subtitle')}
      />
      <ContentCard>
        <Tabs
          activeKey={tab}
          onChange={setTab}
          items={[
            {
              key: 'open',
              label: data ? `${t('tab.open')} (${open.length})` : t('tab.open'),
              children: list(open, 'empty.open'),
            },
            {
              key: 'past',
              label: t('tab.past'),
              children: list(past, 'empty.past'),
            },
          ]}
        />
      </ContentCard>
    </>
  )
}
