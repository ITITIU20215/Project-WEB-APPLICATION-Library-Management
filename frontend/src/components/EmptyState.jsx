import { Empty } from 'antd'
import { useTranslation } from 'react-i18next'

export default function EmptyState({ message, action }) {
  const { t } = useTranslation()
  return (
    <Empty
      image={Empty.PRESENTED_IMAGE_SIMPLE}
      description={message ?? t('common:state.empty')}
    >
      {action}
    </Empty>
  )
}
