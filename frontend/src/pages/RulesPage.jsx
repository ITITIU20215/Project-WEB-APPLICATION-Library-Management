import { Col, Row, Skeleton } from 'antd'
import {
  ClockCircleOutlined,
  DollarOutlined,
  InboxOutlined,
  ReadOutlined,
} from '@ant-design/icons'
import { useTranslation } from 'react-i18next'
import { listSettings } from '../api/settings.js'
import ContentCard from '../components/ContentCard.jsx'
import ErrorState from '../components/ErrorState.jsx'
import PageHeader from '../components/PageHeader.jsx'
import { useApi } from '../hooks/useApi.js'
import { useLanguage } from '../i18n/useLanguage.js'
import { formatMoney } from '../utils/format.js'
import './rules.css'

function RuleCard({ icon, title, items }) {
  return (
    <ContentCard
      title={
        <span className="rules-card__title">
          {icon}
          {title}
        </span>
      }
      style={{ height: 'calc(100% - 16px)' }}
    >
      <ul className="rules-list">
        {items.filter(Boolean).map((text) => (
          <li key={text}>{text}</li>
        ))}
      </ul>
    </ContentCard>
  )
}

// F09: the current rules as sentences, built from the public settings.
export default function RulesPage() {
  const { t } = useTranslation(['rules', 'nav', 'common'])
  const { lang } = useLanguage()
  const { data, error, reload } = useApi(() => listSettings(), [])

  const header = (
    <PageHeader
      breadcrumb={[t('nav:group.find'), t('nav:item.rules')]}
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
        <Row gutter={16}>
          {[0, 1, 2, 3].map((i) => (
            <Col key={i} xs={24} lg={12}>
              <ContentCard>
                <Skeleton active paragraph={{ rows: 3 }} />
              </ContentCard>
            </Col>
          ))}
        </Row>
      </>
    )

  const value = (key) => {
    const s = data.find((x) => x.key === key)
    const n = Number(s?.value)
    return s && Number.isFinite(n) ? n : null
  }
  const money = (key) =>
    value(key) == null ? null : formatMoney(value(key), lang)
  const count = (key, k) =>
    value(key) == null ? null : t(k, { count: value(key) })

  const renewals = value('loan.max.renewals')
  const cards = [
    {
      key: 'loans',
      icon: <ReadOutlined aria-hidden="true" />,
      items: [
        count('loan.max.active', 'loans.limit'),
        count('loan.period.days', 'loans.period'),
        renewals === 0
          ? t('loans.noRenewals')
          : count('loan.max.renewals', 'loans.renewals'),
        renewals !== 0 && t('loans.renewBlocked'),
      ],
    },
    {
      key: 'fines',
      icon: <DollarOutlined aria-hidden="true" />,
      items: [
        money('fine.per.day') &&
          t('fines.perDay', { amount: money('fine.per.day') }),
        money('fine.block.threshold') &&
          t('fines.block', { amount: money('fine.block.threshold') }),
        t('fines.pay'),
      ],
    },
    {
      key: 'holds',
      icon: <InboxOutlined aria-hidden="true" />,
      items: [
        t('holds.when'),
        count('hold.pickup.days', 'holds.pickup'),
        t('holds.notify'),
      ],
    },
    {
      key: 'hours',
      icon: <ClockCircleOutlined aria-hidden="true" />,
      items: [t('common:footer.hours')],
    },
  ]

  return (
    <>
      {header}
      <Row gutter={16}>
        {cards.map((c) => (
          <Col key={c.key} xs={24} lg={12}>
            <RuleCard
              icon={c.icon}
              title={t(`${c.key}.title`)}
              items={c.items}
            />
          </Col>
        ))}
      </Row>
    </>
  )
}
