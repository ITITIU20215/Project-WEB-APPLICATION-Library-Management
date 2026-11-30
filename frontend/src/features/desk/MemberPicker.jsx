import { useEffect, useRef, useState } from 'react'
import { Alert, Button, Select, Skeleton, Spin } from 'antd'
import { useTranslation } from 'react-i18next'
import { listLoans } from '../../api/circulation.js'
import { memberFineSummary } from '../../api/fines.js'
import { searchUsers } from '../../api/users.js'
import StatusChip from '../../components/StatusChip.jsx'
import { useApi } from '../../hooks/useApi.js'
import { useLanguage } from '../../i18n/useLanguage.js'
import { tokens } from '../../theme/tokens.js'
import { formatMoney } from '../../utils/format.js'
import { memberDeskStatus } from './deskView.js'
import './desk.css'

const DEBOUNCE_MS = 300
const ERROR_WARNINGS = ['inactive', 'blocked', 'limit']

// Search-as-you-type over members (F02), then the member's desk status:
// loans n / max, fines against the limit, and what blocks a checkout.
export default function MemberPicker({
  member,
  onChange,
  maxLoans,
  refreshKey,
}) {
  const { t } = useTranslation('desk')
  const { lang } = useLanguage()
  const [query, setQuery] = useState('')
  const [options, setOptions] = useState([])
  const [searching, setSearching] = useState(false)
  const latest = useRef(0)

  useEffect(() => {
    const q = query.trim()
    if (!q) return undefined
    const run = ++latest.current
    const timer = setTimeout(() => {
      setSearching(true)
      searchUsers({ q, role: 'MEMBER', size: 10 })
        .then((page) => {
          if (run === latest.current) setOptions(page.content ?? [])
        })
        .catch(() => {
          if (run === latest.current) setOptions([])
        })
        .finally(() => {
          if (run === latest.current) setSearching(false)
        })
    }, DEBOUNCE_MS)
    return () => clearTimeout(timer)
  }, [query])

  const summary = useApi(
    () =>
      member
        ? Promise.all([
            listLoans({ memberId: member.id, status: 'ACTIVE', size: 100 }),
            memberFineSummary(member.id),
          ])
        : Promise.resolve(null),
    [member?.id, refreshKey],
  )

  if (!member) {
    return (
      <Select
        showSearch
        autoFocus
        size="large"
        style={{ width: '100%' }}
        placeholder={t('member.search')}
        aria-label={t('member.search')}
        filterOption={false}
        onSearch={setQuery}
        notFoundContent={
          searching ? (
            <Spin size="small" />
          ) : query.trim() ? (
            t('member.noMatch')
          ) : null
        }
        options={options.map((u) => ({
          value: u.id,
          label: `${u.fullName} · ${u.email}`,
        }))}
        onChange={(id) => onChange(options.find((u) => u.id === id) ?? null)}
      />
    )
  }

  const [loans, fines] = summary.data ?? []
  const status = summary.data
    ? memberDeskStatus({
        member,
        activeLoans: loans?.content,
        fines,
        maxLoans,
      })
    : null

  return (
    <div className="member-card">
      <div className="member-card__head">
        <div>
          <div className="member-card__name">{member.fullName}</div>
          <div className="member-card__email">{member.email}</div>
        </div>
        <StatusChip kind="user" status={member.status} />
      </div>
      {!status ? (
        <Skeleton active title={false} paragraph={{ rows: 2 }} />
      ) : (
        <>
          <dl className="member-card__stats">
            <div>
              <dt>{t('member.loans')}</dt>
              <dd>
                {status.activeCount} / {status.maxLoans ?? '—'}
              </dd>
            </div>
            <div>
              <dt>{t('member.fines')}</dt>
              <dd
                style={{
                  color:
                    status.outstanding > 0
                      ? tokens.status.danger.fg
                      : undefined,
                }}
              >
                {t('member.finesOf', {
                  amount: formatMoney(status.outstanding, lang),
                  limit:
                    status.threshold == null
                      ? '—'
                      : formatMoney(status.threshold, lang),
                })}
              </dd>
            </div>
          </dl>
          {status.warnings.map((w) => (
            <Alert
              key={w}
              type={ERROR_WARNINGS.includes(w) ? 'error' : 'warning'}
              showIcon
              title={t(`member.warning.${w}`, { count: status.overdueCount })}
              style={{ marginTop: 8 }}
            />
          ))}
        </>
      )}
      <Button
        type="link"
        style={{ paddingInline: 0, marginTop: 8 }}
        onClick={() => {
          setOptions([])
          setQuery('')
          onChange(null)
        }}
      >
        {t('member.change')}
      </Button>
    </div>
  )
}
