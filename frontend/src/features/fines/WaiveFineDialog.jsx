import { App, Form, Input } from 'antd'
import { useTranslation } from 'react-i18next'
import { waiveFine } from '../../api/fines.js'
import FineDialog from './FineDialog.jsx'

// F08 BR-6: an Admin waives an unpaid fine; a reason is required.
export default function WaiveFineDialog({ fine, onClose, onDone }) {
  const { t } = useTranslation('fines')
  const { message } = App.useApp()

  const submit = async (f, { reason }) => {
    await waiveFine(f.id, reason.trim())
    message.success(t('waiveDialog.done', { member: f.member.fullName }))
    onDone()
  }

  return (
    <FineDialog
      fine={fine}
      title={t('waiveDialog.title')}
      submitText={t('waiveDialog.submit')}
      danger
      onSubmit={submit}
      onClose={onClose}
    >
      <p className="fine-dialog__hint">{t('waiveDialog.hint')}</p>
      <Form.Item
        name="reason"
        label={t('waiveDialog.reason')}
        rules={[
          {
            required: true,
            whitespace: true,
            message: t('waiveDialog.reasonRequired'),
          },
          { max: 500 },
        ]}
      >
        <Input.TextArea
          autoFocus
          rows={3}
          maxLength={500}
          showCount
          placeholder={t('waiveDialog.reasonPlaceholder')}
        />
      </Form.Item>
    </FineDialog>
  )
}
