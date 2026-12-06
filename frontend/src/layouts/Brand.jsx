import { Segmented } from 'antd'
import { Link } from 'react-router'
import { useTranslation } from 'react-i18next'
import logo from '../assets/hcmiu-logo.svg'
import { useLanguage } from '../i18n/useLanguage.js'

// Shared by the app header and the login/register layout. Kept apart from
// Header.jsx so the login page does not load the header's menus.

export function LanguageSwitch() {
  const { t } = useTranslation('nav')
  const { lang, setLang } = useLanguage()
  return (
    <Segmented
      size="small"
      aria-label={t('header.languageSwitch')}
      value={lang === 'en' ? 'EN' : 'VI'}
      options={['VI', 'EN']}
      onChange={(v) => setLang(v.toLowerCase())}
    />
  )
}

export function BrandBlock() {
  const { t } = useTranslation('common')
  return (
    <>
      <Link to="/" className="app-header__logo" aria-label={t('app.name')}>
        <img src={logo} alt="" />
      </Link>
      <div className="app-header__name">
        <div className="app-header__title">{t('app.name')}</div>
        <div className="app-header__subtitle">{t('app.subtitle')}</div>
      </div>
    </>
  )
}
