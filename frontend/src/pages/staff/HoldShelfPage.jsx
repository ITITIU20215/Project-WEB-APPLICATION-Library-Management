import { useEffect, useMemo, useRef, useState } from 'react'
import { Select, Tabs, Tag } from 'antd'
import { useTranslation } from 'react-i18next'
import { Link, useSearchParams } from 'react-router'
import { listReservations } from '../../api/reservations.js'
import { searchBooks } from '../../api/search.js'
import ContentCard from '../../components/ContentCard.jsx'
import DataTable from '../../components/DataTable.jsx'
import DateText from '../../components/DateText.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import { useTabParam } from '../../hooks/useTabParam.js'
import { tokens } from '../../theme/tokens.js'
import { libraryToday } from '../../utils/format.js'
import '../../features/desk/desk.css'

const DEBOUNCE_MS = 300
const READY = { status: 'READY' }

const bookCell = (r) => <Link to={`/books/${r.book.id}`}>{r.book.title}</Link>

// Books found by title for the Queue filter; the chosen one stays listed.
function BookFilter({ value, onChange }) {
  const { t } = useTranslation('desk')
  const [query, setQuery] = useState('')
  const [options, setOptions] = useState([])
  const latest = useRef(0)

  useEffect(() => {
    const run = ++latest.current
    const timer = setTimeout(() => {
      searchBooks({ q: query.trim() || undefined, size: 10 })
        .then((page) => {
          if (run === latest.current) setOptions(page.content ?? [])
        })
        .catch(() => {})
    }, DEBOUNCE_MS)
    return () => clearTimeout(timer)
  }, [query])

  return (
    <Select
      showSearch
      allowClear
      style={{ width: 'min(100%, 360px)', marginBottom: 12 }}
      placeholder={t('holds.filterBook')}
      aria-label={t('holds.filterBook')}
      filterOption={false}
      onSearch={setQuery}
      value={value}
      onChange={(v) => onChange(v ?? null)}
      options={options.map((b) => ({ value: b.id, label: b.title }))}
    />
  )
}

// F07 /staff/reservations: Ready (pickup shelf) and Queue (PENDING by book).
export default function HoldShelfPage() {
  const { t } = useTranslation(['desk', 'nav'])
  const [tab, setTab] = useTabParam('ready')
  const [searchParams, setSearchParams] = useSearchParams()
  const bookId = Number(searchParams.get('bookId')) || null
  const queueFilters = useMemo(
    () => (bookId ? { status: 'PENDING', bookId } : { status: 'PENDING' }),
    [bookId],
  )
  const today = libraryToday()

  const readyColumns = [
    {
      key: 'barcode',
      title: t('holds.col.barcode'),
      render: (_, r) => (
        <span className="desk-barcode">{r.copy?.barcode ?? '—'}</span>
      ),
    },
    { key: 'book', title: t('holds.col.book'), render: (_, r) => bookCell(r) },
    {
      key: 'member',
      title: t('holds.col.member'),
      render: (_, r) => r.member.fullName,
    },
    {
      key: 'readyAt',
      title: t('holds.col.readyAt'),
      render: (_, r) => <DateText value={r.readyAt} />,
    },
    {
      key: 'expires',
      title: t('holds.col.expires'),
      render: (_, r) => (
        <span style={{ whiteSpace: 'nowrap' }}>
          <DateText value={r.expiresAt} />
          {r.expiresAt && r.expiresAt < today && (
            <Tag
              variant="filled"
              style={{
                marginLeft: 8,
                background: tokens.status.danger.bg,
                color: tokens.status.danger.fg,
              }}
            >
              {t('holds.expired')}
            </Tag>
          )}
        </span>
      ),
    },
  ]

  const queueColumns = [
    {
      key: 'position',
      title: t('holds.col.position'),
      render: (_, r) => `#${r.queuePosition}`,
    },
    { key: 'book', title: t('holds.col.book'), render: (_, r) => bookCell(r) },
    {
      key: 'member',
      title: t('holds.col.member'),
      render: (_, r) => r.member.fullName,
    },
    {
      key: 'placed',
      title: t('holds.col.placed'),
      render: (_, r) => <DateText value={r.createdAt} withTime />,
    },
  ]

  const setBook = (id) => {
    const next = new URLSearchParams(searchParams)
    if (id) next.set('bookId', String(id))
    else next.delete('bookId')
    next.delete('page')
    setSearchParams(next)
  }

  return (
    <>
      <PageHeader
        breadcrumb={[t('nav:group.desk'), t('nav:item.holdShelf')]}
        title={t('holds.title')}
        subtitle={t('holds.subtitle')}
      />
      <ContentCard>
        <Tabs
          activeKey={tab}
          onChange={setTab}
          items={[
            {
              key: 'ready',
              label: t('holds.tab.ready'),
              children: (
                <DataTable
                  columns={readyColumns}
                  fetchPage={listReservations}
                  filters={READY}
                  emptyMessage={t('holds.emptyReady')}
                />
              ),
            },
            {
              key: 'queue',
              label: t('holds.tab.queue'),
              children: (
                <>
                  <BookFilter value={bookId} onChange={setBook} />
                  <DataTable
                    columns={queueColumns}
                    fetchPage={listReservations}
                    filters={queueFilters}
                    emptyMessage={t('holds.emptyQueue')}
                  />
                </>
              ),
            },
          ]}
        />
      </ContentCard>
    </>
  )
}
