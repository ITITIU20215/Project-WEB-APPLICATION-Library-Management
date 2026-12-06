import { useTranslation } from 'react-i18next'
import { useLanguage } from '../../i18n/useLanguage.js'
import { formatMoney } from '../../utils/format.js'
import { isKnownSetting, settingId } from './settings.js'

// Setting names and values as people read them: the settings page and the
// audit log show "Loan period" and "21 days", not "loan.period.days" and "21".
export function useSettingText() {
  const { t } = useTranslation('settings')
  const { lang } = useLanguage()
  const grouping = new Intl.NumberFormat(lang === 'vi' ? 'vi-VN' : 'en-US')
  return {
    // `fallback` is used for a key the page does not know yet.
    label: (key, fallback = key) =>
      isKnownSetting(key) ? t(`label.${settingId(key)}`) : fallback,
    value: (unit, n) =>
      unit === 'money'
        ? formatMoney(n, lang)
        : unit
          ? `${grouping.format(n)} ${t(`unit.${unit}`, { count: n })}`
          : grouping.format(n),
  }
}
