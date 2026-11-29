import { useState } from 'react'
import { Alert, App, Button, Form, Input } from 'antd'
import { useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import * as authApi from '../../api/auth.js'
import ContentCard from '../../components/ContentCard.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import { useAuth } from '../../context/AuthContext.jsx'
import { postLoginPath } from '../../routes/access.js'
import { toFormFields } from '../../utils/errors.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'

export default function ChangePasswordPage() {
  const { t } = useTranslation('auth')
  const errorMessage = useErrorMessage()
  const { message } = App.useApp()
  const { user, refreshMe } = useAuth()
  const navigate = useNavigate()
  const [form] = Form.useForm()
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState(null)

  const onFinish = async ({ currentPassword, newPassword }) => {
    setSaving(true)
    setError(null)
    try {
      await authApi.changePassword({ currentPassword, newPassword })
      const fresh = await refreshMe()
      message.success(t('toast.passwordChanged'))
      navigate(postLoginPath(fresh ?? { ...user, mustChangePassword: false }), {
        replace: true,
      })
    } catch (err) {
      const fields = err?.response?.data?.fieldErrors
      if (err?.response?.status === 400 && fields?.length)
        form.setFields(toFormFields(fields))
      else if (err?.response?.status === 403)
        form.setFields([
          { name: 'currentPassword', errors: [errorMessage(err)] },
        ])
      else setError(errorMessage(err))
      setSaving(false)
    }
  }

  const required = { required: true, message: t('validation.required') }

  return (
    <>
      <PageHeader title={t('changePassword.title')} />
      <ContentCard style={{ maxWidth: 480 }}>
        {user?.mustChangePassword && (
          <Alert
            type="warning"
            showIcon
            title={t('changePassword.forced')}
            style={{ marginBottom: 16 }}
          />
        )}
        {error && (
          <Alert
            type="error"
            showIcon
            title={error}
            style={{ marginBottom: 16 }}
          />
        )}
        <Form
          form={form}
          layout="vertical"
          requiredMark={false}
          onFinish={onFinish}
        >
          <Form.Item
            name="currentPassword"
            label={t('field.currentPassword')}
            rules={[required]}
          >
            <Input.Password autoComplete="current-password" />
          </Form.Item>
          <Form.Item
            name="newPassword"
            label={t('field.newPassword')}
            rules={[required, { min: 8, message: t('validation.passwordMin') }]}
          >
            <Input.Password autoComplete="new-password" />
          </Form.Item>
          <Form.Item
            name="confirm"
            label={t('field.confirmNewPassword')}
            dependencies={['newPassword']}
            rules={[
              required,
              ({ getFieldValue }) => ({
                validator: (_, v) =>
                  !v || getFieldValue('newPassword') === v
                    ? Promise.resolve()
                    : Promise.reject(
                        new Error(t('validation.passwordMismatch')),
                      ),
              }),
            ]}
          >
            <Input.Password autoComplete="new-password" />
          </Form.Item>
          <Button type="primary" htmlType="submit" loading={saving}>
            {t('changePassword.submit')}
          </Button>
        </Form>
      </ContentCard>
    </>
  )
}
