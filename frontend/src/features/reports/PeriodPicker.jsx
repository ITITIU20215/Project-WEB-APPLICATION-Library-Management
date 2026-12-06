import { useState } from 'react'
import { DatePicker, Segmented } from 'antd'
import dayjs from 'dayjs'
import { useTranslation } from 'react-i18next'
import { useLanguage } from '../../i18n/useLanguage.js'
import { libraryToday } from '../../utils/format.js'
import { MAX_PERIOD_DAYS } from './reports.js'

const MONTH = 'YYYY-MM'
const DAY = 'YYYY-MM-DD'

// F10 period: a month, or a date range of at most 366 days. An empty period
// is the server's current month. `monthOnly` hides the range choice.
export default function PeriodPicker({ period, onChange, monthOnly = false }) {
  const { t } = useTranslation('reports')
  const { lang } = useLanguage()
  const [mode, setMode] = useState(period.from ? 'range' : 'month')
  const endOfToday = dayjs(libraryToday(), DAY).endOf('day')

  const month = (
    <DatePicker
      picker="month"
      allowClear
      format={lang === 'vi' ? 'MM/YYYY' : 'MMM YYYY'}
      placeholder={t('period.thisMonth')}
      aria-label={t('period.month')}
      value={period.month ? dayjs(period.month, MONTH) : null}
      disabledDate={(d) => d.isAfter(endOfToday, 'month')}
      onChange={(d) => onChange(d ? { month: d.format(MONTH) } : {})}
    />
  )
  if (monthOnly) return month

  // A range may not pass today or span more than MAX_PERIOD_DAYS days.
  const outOfRange = (d, { from } = {}) =>
    d.isAfter(endOfToday) ||
    (from != null && Math.abs(d.diff(from, 'day')) >= MAX_PERIOD_DAYS)

  return (
    <div className="period-picker">
      <Segmented
        aria-label={t('period.label')}
        value={mode}
        onChange={setMode}
        options={[
          { value: 'month', label: t('period.month') },
          { value: 'range', label: t('period.range') },
        ]}
      />
      {mode === 'month' ? (
        month
      ) : (
        <DatePicker.RangePicker
          format={lang === 'vi' ? 'DD/MM/YYYY' : 'D MMM YYYY'}
          aria-label={t('period.range')}
          placeholder={[t('period.from'), t('period.to')]}
          title={t('period.rangeHint', { days: MAX_PERIOD_DAYS })}
          value={
            period.from
              ? [dayjs(period.from, DAY), dayjs(period.to, DAY)]
              : null
          }
          disabledDate={outOfRange}
          onChange={(range) =>
            onChange(
              range?.[0] && range?.[1]
                ? { from: range[0].format(DAY), to: range[1].format(DAY) }
                : {},
            )
          }
        />
      )}
    </div>
  )
}
