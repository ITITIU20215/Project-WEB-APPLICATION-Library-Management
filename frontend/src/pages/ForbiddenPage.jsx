import { Button, Result } from 'antd'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'

export default function ForbiddenPage() {
  const { t } = useTranslation()
  return (
    <Result
      status="403"
      title={t('errors:forbidden')}
      extra={
        <Link to="/">
          <Button type="primary">{t('common:action.home')}</Button>
        </Link>
      }
    />
  )
}
