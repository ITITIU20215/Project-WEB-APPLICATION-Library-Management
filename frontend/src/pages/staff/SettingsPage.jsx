import { useState } from 'react'
import { Alert, Button, Skeleton } from 'antd'
import { HistoryOutlined } from '@ant-design/icons'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { listSettings } from '../../api/settings.js'
import ContentCard from '../../components/ContentCard.jsx'
import ErrorState from '../../components/ErrorState.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import SettingRow from '../../features/settings/SettingRow.jsx'
import { groupSettings } from '../../features/settings/settings.js'
import { useApi } from '../../hooks/useApi.js'
import '../../features/settings/settings.css'

// F09: the Admin edits the library's rules, one setting at a time.
export default function SettingsPage() {
  const { t } = useTranslation(['settings', 'nav'])
  const { data, error, reload } = useApi(() => listSettings(), [])
  // Saved responses, so a save shows at once without reloading the list.
  const [saved, setSaved] = useState({})

  const header = (
    <PageHeader
      breadcrumb={[t('nav:group.system'), t('nav:item.settings')]}
      title={t('title')}
      subtitle={t('subtitle')}
      actions={
        <Link to="/staff/audit?entityType=SETTING">
          <Button icon={<HistoryOutlined />}>{t('history')}</Button>
        </Link>
      }
    />
  )
  if (error)
    return (
      <>
        {header}
        <ErrorState error={error} onRetry={reload} />
      </>
    )

  const settings = data?.map((s) => saved[s.key] ?? s)
  const groups = groupSettings(settings)

  return (
    <>
      {header}
      <Alert
        className="settings-note"
        type="info"
        showIcon
        title={t('note.title')}
        description={
          <>
            {t('note.body')} <Link to="/rules">{t('note.rules')}</Link>
          </>
        }
      />
      {!data ? (
        <ContentCard>
          <Skeleton active paragraph={{ rows: 6 }} />
        </ContentCard>
      ) : (
        groups.map((g) => (
          <ContentCard key={g.key} title={t(`group.${g.key}`)}>
            {g.items.map((s) => (
              <SettingRow
                key={`${s.key}:${s.value}:${s.updatedAt}`}
                setting={s}
                onSaved={(res) =>
                  setSaved((prev) => ({ ...prev, [s.key]: res }))
                }
              />
            ))}
          </ContentCard>
        ))
      )}
    </>
  )
}
