import { useTranslation } from 'react-i18next'

export function useLanguage() {
  const { i18n } = useTranslation()
  const lang = i18n.resolvedLanguage === 'en' ? 'en' : 'vi'
  return { lang, setLang: (l) => i18n.changeLanguage(l) }
}
