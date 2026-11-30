import { Empty } from 'antd'
import { useTranslation } from 'react-i18next'
import { useLocation } from 'react-router'
import PageHeader from '../components/PageHeader.jsx'
import ContentCard from '../components/ContentCard.jsx'
import { menuFor } from '../layouts/menu.js'

const labelKeys = new Map()
for (const role of ['ADMIN', 'MEMBER', null])
  for (const g of menuFor(role))
    for (const i of g.items)
      if (!labelKeys.has(i.path)) labelKeys.set(i.path, i.labelKey)

// Stand-in for pages that later tasks build; each task swaps its own routes.
export default function PlaceholderPage() {
  const { t } = useTranslation()
  const { pathname } = useLocation()
  const key = labelKeys.get(pathname)
  return (
    <>
      <PageHeader
        title={key ? t(`nav:${key}`) : t('common:state.underConstruction')}
      />
      <ContentCard>
        <Empty
          description={`${t('common:state.underConstruction')}. ${t('common:placeholder.hint')}`}
        />
      </ContentCard>
    </>
  )
}
