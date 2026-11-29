import { Alert, Button } from 'antd'
import { useTranslation } from 'react-i18next'
import { useErrorMessage } from '../utils/useErrorMessage.js'

export default function ErrorState({ error, onRetry }) {
  const { t } = useTranslation()
  const message = useErrorMessage()
  return (
    <Alert
      type="error"
      showIcon
      title={message(error)}
      action={
        onRetry && (
          <Button size="small" onClick={onRetry}>
            {t('common:action.retry')}
          </Button>
        )
      }
    />
  )
}
