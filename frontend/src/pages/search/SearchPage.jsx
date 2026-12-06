import { useEffect, useMemo, useState } from 'react'
import {
  Badge,
  Button,
  Drawer,
  Grid,
  Input,
  Pagination,
  Select,
  Skeleton,
} from 'antd'
import { FilterOutlined, PlusOutlined } from '@ant-design/icons'
import { useTranslation } from 'react-i18next'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router'
import { listCategoriesWithCounts, searchBooks } from '../../api/search.js'
import ContentCard from '../../components/ContentCard.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import ErrorState from '../../components/ErrorState.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import { useAuth } from '../../context/AuthContext.jsx'
import StaffBookActions from '../../features/books/StaffBookActions.jsx'
import BookResultCard from '../../features/search/BookResultCard.jsx'
import FilterPanel from '../../features/search/FilterPanel.jsx'
import {
  activeFilterCount,
  NO_FILTERS,
  parseSearchQuery,
  SORT_KEYS,
  sortKeyOf,
  toApiParams,
  toSearchParams,
} from '../../features/search/searchQuery.js'
import { useApi } from '../../hooks/useApi.js'
import { isStaff } from '../../routes/access.js'
import { tokens } from '../../theme/tokens.js'
import '../../features/search/search.css'

const DEBOUNCE_MS = 300

function ResultSkeleton() {
  return (
    <div className="search-results" aria-hidden="true">
      {Array.from({ length: 6 }, (_, i) => (
        <div key={i} className="book-card">
          <Skeleton
            active
            avatar={{ shape: 'square', size: 60 }}
            title={{ width: '80%' }}
            paragraph={{ rows: 2, width: ['55%', '35%'] }}
          />
        </div>
      ))}
    </div>
  )
}

export default function SearchPage() {
  const { t } = useTranslation(['search', 'nav', 'common', 'catalog'])
  const staff = isStaff(useAuth().role)
  const [searchParams, setSearchParams] = useSearchParams()
  const { id: routeCategory } = useParams()
  const navigate = useNavigate()
  const screens = Grid.useBreakpoint()
  const stacked = screens.lg === false
  const [drawerOpen, setDrawerOpen] = useState(false)

  const query = useMemo(
    () => parseSearchQuery(searchParams, { categoryId: routeCategory }),
    [searchParams, routeCategory],
  )
  const apiParams = toApiParams(query)
  const results = useApi(() => searchBooks(apiParams), [apiParams])
  const categories = useApi(() => listCategoriesWithCounts(), [])

  // Every change lands in the URL. /categories/:id hands over to /search.
  const apply = (patch, { replace = false, keepPage = false } = {}) => {
    const next = { ...query, ...(keepPage ? {} : { page: 0 }), ...patch }
    const params = toSearchParams(next)
    if (routeCategory) {
      const qs = params.toString()
      navigate(`/search${qs ? `?${qs}` : ''}`, { replace })
    } else {
      setSearchParams(params, { replace })
    }
  }

  // The box follows the URL (Back, links) and writes to it after a pause.
  const [text, setText] = useState(query.q)
  const [shownQ, setShownQ] = useState(query.q)
  if (shownQ !== query.q) {
    setShownQ(query.q)
    setText(query.q)
  }
  useEffect(() => {
    const q = text.trim()
    if (q === query.q) return undefined
    const timer = setTimeout(
      () => apply({ q, sort: null }, { replace: true }),
      DEBOUNCE_MS,
    )
    return () => clearTimeout(timer)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [text])

  const categoryList = categories.data
  const categoryName = (id) => categoryList?.find((c) => c.id === id)?.name
  const routeCategoryInfo =
    routeCategory != null
      ? categoryList?.find((c) => c.id === query.categoryId)
      : null

  const filterCount = activeFilterCount(query)
  const panel = (
    <FilterPanel
      query={query}
      categories={categoryList}
      categoriesFailed={Boolean(categories.error)}
      onRetryCategories={categories.reload}
      onChange={(patch) => apply(patch)}
    />
  )

  const page = results.data
  const rows = page?.content ?? []
  const sortKey = sortKeyOf(query)

  let body
  if (results.error) {
    body = <ErrorState error={results.error} onRetry={results.reload} />
  } else if (!page) {
    body = <ResultSkeleton />
  } else if (rows.length === 0) {
    body = (
      <EmptyState
        message={
          <>
            <div>{t('results.empty')}</div>
            <div style={{ fontSize: 13 }}>{t('results.emptyHint')}</div>
          </>
        }
        action={
          filterCount > 0 ? (
            <Button onClick={() => apply(NO_FILTERS)}>
              {t('filters.clear')}
            </Button>
          ) : query.q ? (
            <Button
              onClick={() => {
                setText('')
                apply({ q: '', sort: null })
              }}
            >
              {t('filters.clearSearch')}
            </Button>
          ) : null
        }
      />
    )
  } else {
    body = (
      <>
        <div
          className={`search-results${results.loading ? ' search-results--loading' : ''}`}
          aria-busy={results.loading}
        >
          {rows.map((book) => (
            <BookResultCard
              key={book.id}
              book={book}
              categoryName={categoryName(book.categoryId)}
              actions={
                staff ? (
                  <StaffBookActions
                    book={book}
                    size="small"
                    onDeleted={results.reload}
                  />
                ) : null
              }
            />
          ))}
        </div>
        {page.totalPages > 1 && (
          <Pagination
            className="search-pagination"
            current={page.page + 1}
            pageSize={page.size}
            total={page.totalElements}
            showSizeChanger={false}
            onChange={(p) => {
              apply({ page: p - 1 }, { keepPage: true })
              window.scrollTo({ top: 0 })
            }}
          />
        )}
      </>
    )
  }

  return (
    <>
      <PageHeader
        breadcrumb={[
          t('nav:group.find'),
          t('nav:item.search'),
          ...(routeCategoryInfo ? [routeCategoryInfo.name] : []),
        ]}
        title={routeCategoryInfo?.name ?? t('title')}
        subtitle={routeCategoryInfo?.description ?? t('subtitle')}
        actions={
          staff ? (
            <Link to="/staff/books/new">
              <Button type="primary" icon={<PlusOutlined />}>
                {t('catalog:bookActions.add')}
              </Button>
            </Link>
          ) : null
        }
      />

      <Input.Search
        className="search-bar"
        size="large"
        allowClear
        enterButton={t('common:action.search')}
        placeholder={t('placeholder')}
        aria-label={t('placeholder')}
        value={text}
        maxLength={100}
        onChange={(e) => setText(e.target.value)}
        onSearch={(value) => {
          const q = value.trim()
          setText(value)
          if (q !== query.q) apply({ q, sort: null })
        }}
      />

      <div
        className={`search-layout${stacked ? ' search-layout--stacked' : ''}`}
      >
        {!stacked && (
          <ContentCard
            className="search-layout__filters"
            title={t('filters.title')}
          >
            {panel}
          </ContentCard>
        )}

        <div>
          <div className="search-toolbar">
            <span className="search-toolbar__count" aria-live="polite">
              {page && !results.error
                ? t('results.count', { count: page.totalElements })
                : ' '}
            </span>
            <div className="search-toolbar__controls">
              {stacked && (
                <Badge count={filterCount} size="small">
                  <Button
                    icon={<FilterOutlined />}
                    onClick={() => setDrawerOpen(true)}
                  >
                    {t('filters.open')}
                  </Button>
                </Badge>
              )}
              <Select
                aria-label={t('sort.label')}
                value={sortKey}
                onChange={(sort) => apply({ sort })}
                options={SORT_KEYS.map((k) => ({
                  value: k,
                  label: t(`sort.${k}`),
                }))}
                style={{ minWidth: 190 }}
                prefix={
                  <span style={{ color: tokens.muted }}>
                    {t('sort.label')}:
                  </span>
                }
              />
            </div>
          </div>
          {body}
        </div>
      </div>

      {stacked && (
        <Drawer
          title={t('filters.title')}
          placement="left"
          size={320}
          open={drawerOpen}
          onClose={() => setDrawerOpen(false)}
          footer={
            <Button type="primary" block onClick={() => setDrawerOpen(false)}>
              {page
                ? `${t('filters.showResults')} (${page.totalElements})`
                : t('filters.showResults')}
            </Button>
          }
        >
          {panel}
        </Drawer>
      )}
    </>
  )
}
