export const SUPPORTED_LANGS = ['vi', 'en']
export const LANG_KEY = 'lib.lang'

export function getInitialLanguage(storage) {
  try {
    const stored = storage?.getItem(LANG_KEY)
    return SUPPORTED_LANGS.includes(stored) ? stored : 'vi'
  } catch {
    return 'vi'
  }
}

export function persistLanguage(storage, lang) {
  try {
    storage?.setItem(LANG_KEY, lang)
  } catch {
    // storage blocked: the choice just won't be remembered
  }
}
