import { useState } from 'react'
import { Alert, Button, Form, Modal } from 'antd'
import { useTranslation } from 'react-i18next'
import MoneyText from '../../components/MoneyText.jsx'
import { toFormFields } from '../../utils/errors.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'
import './fines.css'

// Shared shell for the fine dialogs: the fine summary, a form that is fresh
// on every open, server errors on fields or in an Alert, and its own buttons.
export default function FineDialog({
  fine,
  title,
  submitText,
  danger = false,
  initialValues,
  onSubmit,
  onClose,
  fieldForCode = {},
  children,
}) {
  // Keep the last fine while the dialog animates closed.
  const [shown, setShown] = useState(fine)
  if (fine && fine !== shown) setShown(fine)
  const current = fine ?? shown

  return (
    <Modal
      open={Boolean(fine)}
      title={title}
      footer={null}
      onCancel={onClose}
      destroyOnHidden
      afterClose={() => setShown(null)}
    >
      {current && (
        <FineForm
          fine={current}
          submitText={submitText}
          danger={danger}
          initialValues={initialValues?.(current)}
          onSubmit={onSubmit}
          onClose={onClose}
          fieldForCode={fieldForCode}
        >
          {children}
        </FineForm>
      )}
    </Modal>
  )
}

function FineForm({
  fine,
  submitText,
  danger,
  initialValues,
  onSubmit,
  onClose,
  fieldForCode,
  children,
}) {
  const { t } = useTranslation(['fines', 'common'])
  const errorMessage = useErrorMessage()
  const [form] = Form.useForm()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)

  const onFinish = async (values) => {
    setBusy(true)
    setError(null)
    try {
      await onSubmit(fine, values)
    } catch (err) {
      const data = err?.response?.data
      const field = data?.code && fieldForCode[data.code]
      if (err?.response?.status === 400 && data?.fieldErrors?.length) {
        form.setFields(toFormFields(data.fieldErrors))
      } else if (field) {
        form.setFields([{ name: field, errors: [errorMessage(err)] }])
      } else {
        setError(errorMessage(err))
      }
      setBusy(false)
    }
  }

  return (
    <>
      <div className="fine-dialog__summary">
        <div className="fine-dialog__book">{fine.book.title}</div>
        <div className="fine-dialog__meta">
          {fine.member.fullName} ·{' '}
          {t('daysOverdue', { count: fine.daysOverdue })}
        </div>
        <dl className="fine-dialog__money">
          <div>
            <dt>{t('amount')}</dt>
            <dd>
              <MoneyText amount={fine.amount} />
            </dd>
          </div>
          <div>
            <dt>{t('paid')}</dt>
            <dd>
              <MoneyText amount={fine.paid} />
            </dd>
          </div>
          <div>
            <dt>{t('outstanding')}</dt>
            <dd className="fine-dialog__owed">
              <MoneyText amount={fine.outstanding} />
            </dd>
          </div>
        </dl>
      </div>
      {error && (
        <Alert
          type="error"
          showIcon
          title={error}
          style={{ marginBottom: 12 }}
        />
      )}
      <Form
        form={form}
        layout="vertical"
        requiredMark={false}
        initialValues={initialValues}
        onFinish={onFinish}
      >
        {typeof children === 'function' ? children(fine) : children}
        <div className="fine-dialog__actions">
          <Button onClick={onClose}>{t('common:action.cancel')}</Button>
          <Button
            type="primary"
            danger={danger}
            htmlType="submit"
            loading={busy}
          >
            {submitText}
          </Button>
        </div>
      </Form>
    </>
  )
}
