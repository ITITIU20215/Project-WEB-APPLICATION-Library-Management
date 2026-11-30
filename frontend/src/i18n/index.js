import i18n from 'i18next'
import { initReactI18next } from 'react-i18next'
import dayjs from 'dayjs'
import 'dayjs/locale/vi'
import 'dayjs/locale/en'
import {
  SUPPORTED_LANGS,
  getInitialLanguage,
  persistLanguage,
} from './language.js'

const modules = import.meta.glob('./*/*.json', { eager: true })

function buildResources() {
  const resources = {}
  for (const [file, mod] of Object.entries(modules)) {
    const [, lang, name] = file.match(/^\.\/([^/]+)\/([^/]+)\.json$/)
    if (!SUPPORTED_LANGS.includes(lang)) continue
    resources[lang] ??= {}
    resources[lang][name] = mod.default ?? mod
  }
  return resources
}

function safeStorage() {
  try {
    return window.localStorage
  } catch {
    return undefined
  }
}

export function initI18n() {
  if (i18n.isInitialized) return i18n
  const lng = getInitialLanguage(safeStorage())
  const resources = buildResources()

  i18n.use(initReactI18next).init({
    resources,
    lng,
    fallbackLng: 'vi',
    defaultNS: 'common',
    ns: Object.keys(resources.vi ?? {}),
    interpolation: { escapeValue: false },
    returnNull: false,
  })

  const apply = (l) => {
    document.documentElement.lang = l
    dayjs.locale(l)
  }
  apply(lng)
  i18n.on('languageChanged', (l) => {
    persistLanguage(safeStorage(), l)
    apply(l)
  })
  return i18n
}

export default i18n
