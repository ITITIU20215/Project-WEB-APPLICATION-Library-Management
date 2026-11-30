import { App } from 'antd'
import { useTranslation } from 'react-i18next'

/**
 * Returns `confirm(options)`, a thin wrapper over antd `modal.confirm` from
 * `App.useApp()` (so it follows the ConfigProvider theme and locale). Must be
 * used under antd `<App>`.
 *
 * `options` are the antd `modal.confirm` options (title, content, onOk, ...);
 * okText/cancelText default to the translated common:action.confirm/cancel.
 * Returns the antd modal handle; the action runs in `onOk`.
 */
export function useConfirmDialog() {
  const { t } = useTranslation()
  const { modal } = App.useApp()
  return (options) =>
    modal.confirm({
      okText: t('common:action.confirm'),
      cancelText: t('common:action.cancel'),
      ...options,
    })
}
