import { useTranslation } from 'react-i18next'
import { errorMessage } from './errors.js'

export function useErrorMessage() {
  const { t, i18n } = useTranslation()
  return (err) => errorMessage(err, t, i18n.exists.bind(i18n))
}
