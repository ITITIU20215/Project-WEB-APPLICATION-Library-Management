import { useTranslation } from 'react-i18next'

export default function Footer() {
  const { t } = useTranslation('common')
  return (
    <footer className="app-footer">
      <span>{t('footer.copyright')}</span>
      <span>{t('footer.hours')}</span>
    </footer>
  )
}
