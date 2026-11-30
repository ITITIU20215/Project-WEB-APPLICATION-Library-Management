import { Tag } from 'antd'
import { useTranslation } from 'react-i18next'

const isMock =
  import.meta.env.MODE === 'development' || import.meta.env.MODE === 'demo'

export default function Footer() {
  const { t } = useTranslation('common')
  return (
    <footer className="app-footer">
      <span>{t('footer.copyright')}</span>
      <span>{t('footer.hours')}</span>
      {isMock && <Tag color="gold">{t('demoTag')}</Tag>}
    </footer>
  )
}
