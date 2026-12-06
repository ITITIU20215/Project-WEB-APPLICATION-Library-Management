import { useState } from 'react'
import { Alert, Col, Row, Segmented, Skeleton, Table } from 'antd'
import { useTranslation } from 'react-i18next'
import { useSearchParams } from 'react-router'
import {
  CartesianGrid,
  Legend,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'
import { getCirculation } from '../../../api/reports.js'
import ContentCard from '../../../components/ContentCard.jsx'
import DateText from '../../../components/DateText.jsx'
import ErrorState from '../../../components/ErrorState.jsx'
import KpiCard from '../../../components/KpiCard.jsx'
import PageHeader from '../../../components/PageHeader.jsx'
import CsvButton from '../../../features/reports/CsvButton.jsx'
import PeriodPicker from '../../../features/reports/PeriodPicker.jsx'
import {
  chartDays,
  dayOfMonth,
  readPeriod,
  writePeriod,
} from '../../../features/reports/reports.js'
import { useApi } from '../../../hooks/useApi.js'
import { useLanguage } from '../../../i18n/useLanguage.js'
import { tokens } from '../../../theme/tokens.js'
import { csvFileName } from '../../../utils/csv.js'
import { formatDate, formatMoney, libraryToday } from '../../../utils/format.js'
import '../../../features/reports/reports.css'

const SERIES = ['checkouts', 'returns']
const TOTALS = [
  'checkouts',
  'returns',
  'renewals',
  'borrowers',
  'finesCreated',
  'finesCollected',
]
const MONEY = new Set(['finesCreated', 'finesCollected'])
const AXIS_TEXT = { fill: tokens.muted, fontSize: 12 }

function DayChart({ days, month }) {
  const { t } = useTranslation('reports')
  const { lang } = useLanguage()
  const name = (s) => t(`circulation.col.${s}`)
  return (
    <div
      className="report-chart"
      role="img"
      aria-label={t('circulation.chartLabel', { month })}
    >
      <ResponsiveContainer>
        <LineChart
          data={chartDays(days, libraryToday())}
          margin={{ top: 8, right: 16, bottom: 0, left: -16 }}
        >
          <CartesianGrid vertical={false} stroke={tokens.chartGrid} />
          <XAxis
            dataKey="date"
            tickFormatter={dayOfMonth}
            tick={AXIS_TEXT}
            tickLine={false}
            axisLine={{ stroke: tokens.line }}
            interval="preserveStartEnd"
            minTickGap={8}
          />
          <YAxis
            allowDecimals={false}
            tick={AXIS_TEXT}
            tickLine={false}
            axisLine={false}
            width={48}
          />
          <Tooltip
            labelFormatter={(d) => formatDate(d, lang)}
            formatter={(v, key) => [v, name(key)]}
            cursor={{ stroke: tokens.muted, strokeDasharray: '3 3' }}
            itemStyle={{ color: tokens.text }}
          />
          <Legend
            verticalAlign="top"
            align="right"
            height={32}
            iconType="plainline"
            formatter={(key) => (
              <span style={{ color: tokens.text }}>{name(key)}</span>
            )}
          />
          {SERIES.map((s, i) => (
            <Line
              key={s}
              dataKey={s}
              name={s}
              type="linear"
              stroke={tokens.chart[i]}
              strokeWidth={2}
              dot={false}
              activeDot={{ r: 4, strokeWidth: 2, stroke: tokens.surface }}
              isAnimationActive={false}
            />
          ))}
        </LineChart>
      </ResponsiveContainer>
    </div>
  )
}

// F10 US-3 /staff/reports/circulation (Admin): one month, day by day.
export default function CirculationReportPage() {
  const { t } = useTranslation(['reports', 'nav'])
  const { lang } = useLanguage()
  const [searchParams, setSearchParams] = useSearchParams()
  const { month } = readPeriod(searchParams)
  const [view, setView] = useState('chart')
  const { data, error, reload } = useApi(() => getCirculation(month), [month])

  // The URL's month, or the server's current month once it has answered.
  const shown = month ?? data?.month
  const quiet = data && data.totals.checkouts === 0 && data.totals.returns === 0

  const csvColumns = [
    { header: t('circulation.col.date'), key: 'date' },
    ...SERIES.map((s) => ({ header: t(`circulation.col.${s}`), key: s })),
  ]

  let body
  if (error) body = <ErrorState error={error} onRetry={reload} />
  else if (!data) body = <Skeleton active paragraph={{ rows: 8 }} />
  else
    body = (
      <>
        <Row gutter={[16, 16]} className="report-totals">
          {TOTALS.map((key) => (
            <Col key={key} xs={12} md={8} xl={4}>
              <KpiCard
                label={t(`circulation.total.${key}`)}
                value={
                  MONEY.has(key)
                    ? formatMoney(data.totals[key], lang)
                    : data.totals[key]
                }
                hint={
                  key === 'renewals' ? t('circulation.renewalsHint') : undefined
                }
              />
            </Col>
          ))}
        </Row>
        <ContentCard
          title={t('circulation.chartTitle')}
          extra={
            <Segmented
              size="small"
              value={view}
              onChange={setView}
              options={['chart', 'table'].map((v) => ({
                value: v,
                label: t(`circulation.view.${v}`),
              }))}
            />
          }
        >
          {quiet && (
            <Alert
              type="info"
              showIcon
              title={t('circulation.noActivity')}
              style={{ marginBottom: 12 }}
            />
          )}
          {view === 'chart' ? (
            <DayChart days={data.days} month={data.month} />
          ) : (
            <Table
              size="small"
              rowKey="date"
              dataSource={data.days}
              pagination={false}
              scroll={{ y: 360 }}
              columns={[
                {
                  key: 'date',
                  title: t('circulation.col.date'),
                  render: (_, d) => <DateText value={d.date} />,
                },
                ...SERIES.map((s) => ({
                  key: s,
                  dataIndex: s,
                  align: 'right',
                  title: t(`circulation.col.${s}`),
                })),
              ]}
            />
          )}
        </ContentCard>
      </>
    )

  return (
    <>
      <PageHeader
        breadcrumb={[t('nav:group.reports'), t('nav:item.reportCirculation')]}
        title={t('circulation.title')}
        subtitle={t('circulation.subtitle')}
        actions={
          <CsvButton
            disabled={!data}
            loadRows={async () => data.days}
            columns={csvColumns}
            filename={csvFileName('circulation', shown)}
          />
        }
      />
      <div className="report-toolbar">
        <PeriodPicker
          monthOnly
          period={{ month: shown }}
          onChange={(p) => setSearchParams(writePeriod(searchParams, p))}
        />
      </div>
      {body}
    </>
  )
}
