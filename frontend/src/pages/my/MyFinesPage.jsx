import { Alert, Button, Progress, Skeleton } from 'antd'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { myFines } from '../../api/fines.js'
import { listSettings } from '../../api/settings.js'
import ContentCard from '../../components/ContentCard.jsx'
import DateText from '../../components/DateText.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import ErrorState from '../../components/ErrorState.jsx'
import MoneyText from '../../components/MoneyText.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import StatusChip from '../../components/StatusChip.jsx'
import { fineLevel, settingValue } from '../../features/my/memberStats.js'
import { useApi } from '../../hooks/useApi.js'
import { useLanguage } from '../../i18n/useLanguage.js'
import { tokens } from '../../theme/tokens.js'
import { formatDate, formatMoney } from '../../utils/format.js'
import './my.css'

function FineItem({ fine }) {
  const { t } = useTranslation('fines')
  const { lang } = useLanguage()
  return (
    <li className="fine-item">
      <div className="fine-item__head">
        <Link to={`/books/${fine.book.id}`} className="fine-item__title">
          {fine.book.title}
        </Link>
        <StatusChip kind="fine" status={fine.status} />
      </div>
      <div className="fine-item__meta">
        {t('daysOverdue', { count: fine.daysOverdue })} ·{' '}
        {t('dueReturned', {
          due: formatDate(fine.loan.dueDate, lang),
          returned: fine.loan.returnedAt
            ? formatDate(fine.loan.returnedAt, lang)
            : '—',
        })}
      </div>
      <dl className="fine-item__money">
        <div>
          <dt>{t('amount')}</dt>
          <dd>
            <MoneyText amount={fine.amount} />
          </dd>
        </div>
        <div>
          <dt>{t('paid')}</dt>
          <dd>
            <MoneyText amount={fine.paid} />
          </dd>
        </div>
        <div>
          <dt>{t('outstanding')}</dt>
          <dd
            style={{
              color: fine.outstanding > 0 ? tokens.status.danger.fg : undefined,
            }}
          >
            <MoneyText amount={fine.outstanding} />
          </dd>
        </div>
      </dl>
      {fine.status === 'WAIVED' && fine.waiveReason && (
        <div className="fine-item__meta">
          {t('waived', { reason: fine.waiveReason })}
        </div>
      )}
      <div className="fine-payments">
        <div className="fine-payments__title">{t('payments')}</div>
        {fine.payments?.length ? (
          <ul>
            {fine.payments.map((p) => (
              <li key={p.id}>
                <span>
                  <DateText value={p.createdAt} withTime /> ·{' '}
                  {t(`method.${p.method}`, { defaultValue: p.method })}
                </span>
                <MoneyText amount={p.amount} />
              </li>
            ))}
          </ul>
        ) : (
          <span>{t('noPayments')}</span>
        )}
      </div>
    </li>
  )
}

// F08 /my/fines: balance card, blocked banner, fines with payment history.
export default function MyFinesPage() {
  const { t } = useTranslation(['fines', 'nav', 'common'])
  const { lang } = useLanguage()
  const { data, error, reload } = useApi(
    () =>
      Promise.all([myFines(), listSettings()]).then(([fines, settings]) => ({
        fines,
        settings,
      })),
    [],
  )

  const header = (
    <PageHeader
      breadcrumb={[t('nav:group.mine'), t('nav:item.myFines')]}
      title={t('title')}
      subtitle={t('subtitle')}
    />
  )
  if (error)
    return (
      <>
        {header}
        <ErrorState error={error} onRetry={reload} />
      </>
    )
  if (!data)
    return (
      <>
        {header}
        <ContentCard>
          <Skeleton active paragraph={{ rows: 2 }} />
        </ContentCard>
        <ContentCard>
          <Skeleton active paragraph={{ rows: 5 }} />
        </ContentCard>
      </>
    )

  const { outstandingBalance: owed, blocked, fines } = data.fines
  const threshold = settingValue(data.settings, 'fine.block.threshold', 50000)
  const level = fineLevel(owed, threshold)
  const stroke = level.blocked
    ? tokens.status.danger.fg
    : level.warn
      ? tokens.status.warning.fg
      : tokens.primary

  return (
    <>
      {header}
      {blocked && (
        <Alert
          type="error"
          showIcon
          title={t('blocked')}
          description={t('blockedHint', {
            outstanding: formatMoney(owed, lang),
            threshold: formatMoney(threshold, lang),
          })}
          style={{ marginBottom: 16 }}
        />
      )}
      <ContentCard title={t('balance')}>
        <div className="fine-balance">
          <span
            className="fine-balance__amount"
            style={{ color: owed > 0 ? tokens.status.danger.fg : undefined }}
          >
            {formatMoney(owed, lang)}
          </span>
        </div>
        <Progress
          percent={level.percent}
          showInfo={false}
          size="small"
          strokeColor={stroke}
          aria-hidden="true"
        />
        <p className="fine-balance__hint">
          {owed > 0
            ? t('balanceHint', { amount: formatMoney(threshold, lang) })
            : t('noBalance')}
        </p>
      </ContentCard>
      <ContentCard title={t('list')}>
        {fines.length === 0 ? (
          <EmptyState
            message={t('empty')}
            action={
              <Link to="/my/loans">
                <Button>{t('nav:item.myLoans')}</Button>
              </Link>
            }
          />
        ) : (
          <ul className="hold-list" style={{ gap: 0 }}>
            {fines.map((f) => (
              <FineItem key={f.id} fine={f} />
            ))}
          </ul>
        )}
      </ContentCard>
    </>
  )
}
