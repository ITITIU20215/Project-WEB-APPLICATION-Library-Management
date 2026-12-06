import { Tabs } from 'antd'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate } from 'react-router'
import ContentCard from '../../components/ContentCard.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import CatalogTable from '../../features/catalog/CatalogTable.jsx'
import { CATALOG_TABS, tabOfPath } from '../../features/catalog/catalog.js'

// F03 Catalog (staff): authors, categories and publishers, one tab each.
// The tab is the last part of the path, so each list has its own link.
export default function CatalogPage() {
  const { t } = useTranslation(['catalog', 'nav'])
  const { pathname } = useLocation()
  const navigate = useNavigate()
  const tab = tabOfPath(pathname)

  return (
    <>
      <PageHeader
        breadcrumb={[t('nav:group.manage'), t('nav:item.catalog')]}
        title={t('catalogPage.title')}
        subtitle={t('catalogPage.subtitle')}
      />
      <ContentCard>
        <Tabs
          activeKey={tab}
          onChange={(key) => navigate(`/staff/catalog/${key}`)}
          items={CATALOG_TABS.map((key) => ({
            key,
            label: t(`catalogPage.tab.${key}`),
            children: key === tab ? <CatalogTable key={key} tab={key} /> : null,
          }))}
        />
      </ContentCard>
    </>
  )
}
