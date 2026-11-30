import { Button, Result, Space } from 'antd'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'

export default function NotFoundPage() {
  const { t } = useTranslation()
  return (
    <Result
      status="404"
      title={t('errors:notFound')}
      extra={
        <Space>
          <Link to="/">
            <Button type="primary">{t('common:action.home')}</Button>
          </Link>
          <Link to="/search">
            <Button>{t('common:action.findBooks')}</Button>
          </Link>
        </Space>
      }
    />
  )
}
