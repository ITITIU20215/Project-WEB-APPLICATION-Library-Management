import { Button, Col, Row, Skeleton } from 'antd'
import {
  ReloadOutlined,
  LineChartOutlined,
  TrophyOutlined,
  UserSwitchOutlined,
} from '@ant-design/icons'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { getDashboard } from '../../api/reports.js'
import ContentCard from '../../components/ContentCard.jsx'
import ErrorState from '../../components/ErrorState.jsx'
import KpiCard from '../../components/KpiCard.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import { useAuth } from '../../context/AuthContext.jsx'
import { dashboardCards } from '../../features/reports/reports.js'
import { useApi } from '../../hooks/useApi.js'
import { useLanguage } from '../../i18n/useLanguage.js'
import { formatDate, formatMoney } from '../../utils/format.js'
import '../../features/reports/reports.css'

const GROUPS = [
  ['today', ['checkoutsToday', 'returnsToday']],
  ['loans', ['activeLoans', 'overdueLoans']],
  ['holds', ['holdsReady', 'holdsPending']],
  ['library', ['unpaidFines', 'collection']],
]

const ADMIN_REPORTS = [
  ['/staff/reports/circulation', 'reportCirculation', LineChartOutlined],
  ['/staff/reports/top-books', 'reportTopBooks', TrophyOutlined],
  ['/staff/reports/active-members', 'reportActiveMembers', UserSwitchOutlined],
]

// F10 US-1 /staff: today's figures; each card opens its list.
export default function DashboardPage() {
  const { t } = useTranslation(['reports', 'nav'])
  const { lang } = useLanguage()
  const { role } = useAuth()
  const { data, error, loading, reload } = useApi(getDashboard, [])

  const value = (c) => (c.money ? formatMoney(c.value, lang) : c.value)
  const hint = (c) =>
    c.key === 'collection'
      ? t('dashboard.hint.collection', { count: c.copies })
      : c.alert
        ? t('dashboard.hint.overdueLoans')
        : undefined

  let body
  if (error) body = <ErrorState error={error} onRetry={reload} />
  else if (!data) body = <Skeleton active paragraph={{ rows: 6 }} />
  else {
    const cards = Object.fromEntries(
      dashboardCards(data).map((c) => [c.key, c]),
    )
    body = (
      <Row gutter={[16, 16]}>
        {GROUPS.map(([group, keys]) => (
          <Col key={group} xs={24} md={12} xl={6}>
            <section className="dash-group" aria-labelledby={`dash-${group}`}>
              <h2 id={`dash-${group}`} className="dash-group__title">
                {t(`dashboard.${group}`)}
              </h2>
              {keys.map((key) => {
                const c = cards[key]
                return (
                  <div
                    key={key}
                    className={`dash-card${c.alert ? ' dash-card--alert' : ''}`}
                  >
                    <KpiCard
                      label={t(`dashboard.card.${key}`)}
                      value={value(c)}
                      hint={hint(c)}
                      to={c.to}
                    />
                  </div>
                )
              })}
            </section>
          </Col>
        ))}
      </Row>
    )
  }

  return (
    <>
      <PageHeader
        breadcrumb={[t('nav:group.overview')]}
        title={t('dashboard.title')}
        subtitle={
          data
            ? t('dashboard.subtitle', { date: formatDate(data.date, lang) })
            : null
        }
        actions={
          <Button icon={<ReloadOutlined />} loading={loading} onClick={reload}>
            {t('dashboard.refresh')}
          </Button>
        }
      />
      {body}
      {role === 'ADMIN' && (
        <ContentCard title={t('dashboard.reports')} style={{ marginTop: 16 }}>
          <div className="dash-links">
            {ADMIN_REPORTS.map(([to, key, Icon]) => (
              <Link key={to} to={to} className="dash-link">
                <Icon />
                <span>{t(`nav:item.${key}`)}</span>
              </Link>
            ))}
          </div>
        </ContentCard>
      )}
    </>
  )
}
