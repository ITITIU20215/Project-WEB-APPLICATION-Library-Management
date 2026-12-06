import { useState } from 'react'
import { Button, InputNumber, Radio, Skeleton, Switch } from 'antd'
import { useTranslation } from 'react-i18next'
import { activeFilterCount, LANGUAGES, NO_FILTERS } from './searchQuery.js'
import './search.css'

const MIN_YEAR = 1900
const MAX_YEAR = 2100

// Years are committed on blur or Enter, not on every keystroke.
function YearRange({ yearFrom, yearTo, onCommit }) {
  const { t } = useTranslation('search')
  const [from, setFrom] = useState(yearFrom)
  const [to, setTo] = useState(yearTo)
  const commit = () => {
    if (from !== yearFrom || to !== yearTo)
      onCommit({ yearFrom: from ?? null, yearTo: to ?? null })
  }
  const field = (value, setValue, label) => (
    <InputNumber
      aria-label={label}
      placeholder={label}
      value={value}
      min={MIN_YEAR}
      max={MAX_YEAR}
      precision={0}
      controls={false}
      inputMode="numeric"
      onChange={(v) => setValue(v ?? null)}
      onBlur={commit}
      onPressEnter={commit}
      style={{ width: '100%' }}
    />
  )
  return (
    <div className="filter-panel__years">
      {field(from, setFrom, t('filters.yearFrom'))}
      <span aria-hidden="true">–</span>
      {field(to, setTo, t('filters.yearTo'))}
    </div>
  )
}

export default function FilterPanel({
  query,
  categories,
  categoriesFailed = false,
  onRetryCategories,
  onChange,
}) {
  const { t } = useTranslation('search')
  const hasFilters = activeFilterCount(query) > 0
  let categoryBody
  if (categories) {
    categoryBody = (
      <Radio.Group
        className="filter-panel__radios"
        value={query.categoryId ?? 0}
        onChange={(e) => onChange({ categoryId: e.target.value || null })}
      >
        <Radio value={0}>{t('filters.allCategories')}</Radio>
        {categories.map((c) => (
          <Radio key={c.id} value={c.id}>
            <span className="filter-panel__option">
              <span>{c.name}</span>
              {c.bookCount != null && (
                <span className="filter-panel__count">{c.bookCount}</span>
              )}
            </span>
          </Radio>
        ))}
      </Radio.Group>
    )
  } else if (categoriesFailed) {
    // The search itself still works; only the category list is missing.
    categoryBody = (
      <p className="filter-panel__failed">
        {t('filters.categoriesFailed')}{' '}
        <Button type="link" size="small" onClick={onRetryCategories}>
          {t('common:action.retry')}
        </Button>
      </p>
    )
  } else {
    categoryBody = <Skeleton active title={false} paragraph={{ rows: 5 }} />
  }

  return (
    <div className="filter-panel">
      <section>
        <h2 className="filter-panel__label">{t('filters.category')}</h2>
        {categoryBody}
      </section>

      <section>
        <h2 className="filter-panel__label">{t('filters.language')}</h2>
        <Radio.Group
          className="filter-panel__radios"
          value={query.language ?? ''}
          onChange={(e) => onChange({ language: e.target.value || null })}
          options={[
            { value: '', label: t('filters.anyLanguage') },
            ...LANGUAGES.map((l) => ({ value: l, label: t(`language.${l}`) })),
          ]}
        />
      </section>

      <section>
        <h2 className="filter-panel__label">{t('filters.year')}</h2>
        <YearRange
          key={`${query.yearFrom}-${query.yearTo}`}
          yearFrom={query.yearFrom}
          yearTo={query.yearTo}
          onCommit={onChange}
        />
      </section>

      <section>
        <label className="filter-panel__switch">
          <span>{t('filters.available')}</span>
          <Switch
            checked={query.availableOnly}
            onChange={(checked) => onChange({ availableOnly: checked })}
          />
        </label>
      </section>

      {hasFilters && (
        <Button block onClick={() => onChange(NO_FILTERS)}>
          {t('filters.clear')}
        </Button>
      )}
    </div>
  )
}
