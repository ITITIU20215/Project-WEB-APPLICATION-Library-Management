import { Modal } from 'antd'
import { useTranslation } from 'react-i18next'

// Thin wrapper over Modal.confirm with translated buttons.
// Usage: const confirm = useConfirmDialog(); confirm({ title, content, onOk })
export function useConfirmDialog() {
  const { t } = useTranslation()
  return (options) =>
    Modal.confirm({
      okText: t('common:action.confirm'),
      cancelText: t('common:action.cancel'),
      ...options,
    })
}
