import { useState } from 'react'
import { Alert, App, Button, Form, Input, Space } from 'antd'
import { Link } from 'react-router'
import { useTranslation } from 'react-i18next'
import * as authApi from '../../api/auth.js'
import ContentCard from '../../components/ContentCard.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import { useAuth } from '../../context/AuthContext.jsx'
import { toFormFields } from '../../utils/errors.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'

export default function AccountPage() {
  const { t } = useTranslation(['auth', 'nav'])
  const errorMessage = useErrorMessage()
  const { message } = App.useApp()
  const { user, role, refreshMe } = useAuth()
  const [form] = Form.useForm()
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState(null)

  const onFinish = async ({ fullName, phone }) => {
    setSaving(true)
    setError(null)
    try {
      await authApi.updateMe({
        fullName: fullName.trim(),
        phone: phone?.trim() || undefined,
      })
      await refreshMe()
      message.success(t('auth:toast.profileUpdated'))
    } catch (err) {
      const fields = err?.response?.data?.fieldErrors
      if (err?.response?.status === 400 && fields?.length)
        form.setFields(toFormFields(fields))
      else setError(errorMessage(err))
    } finally {
      setSaving(false)
    }
  }

  return (
    <>
      <PageHeader title={t('auth:account.title')} />
      <ContentCard style={{ maxWidth: 560 }}>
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
          initialValues={{
            fullName: user?.fullName,
            phone: user?.phone ?? '',
          }}
        >
          <Form.Item label={t('auth:field.email')}>
            <Input value={user?.email} readOnly disabled />
          </Form.Item>
          <Form.Item label={t('auth:account.role')}>
            <Input
              value={role ? t(`nav:role.${role}`) : ''}
              readOnly
              disabled
            />
          </Form.Item>
          <Form.Item
            name="fullName"
            label={t('auth:field.fullName')}
            rules={[
              { required: true, message: t('auth:validation.required') },
              { max: 150 },
            ]}
          >
            <Input autoComplete="name" />
          </Form.Item>
          <Form.Item
            name="phone"
            label={t('auth:field.phone')}
            rules={[
              {
                pattern: /^[0-9+ ]{8,20}$/,
                message: t('auth:validation.phone'),
              },
            ]}
          >
            <Input autoComplete="tel" inputMode="tel" />
          </Form.Item>
          <Space wrap>
            <Button type="primary" htmlType="submit" loading={saving}>
              {t('auth:account.update')}
            </Button>
            <Link to="/account/password">
              <Button>{t('auth:changePassword.title')}</Button>
            </Link>
          </Space>
        </Form>
      </ContentCard>
    </>
  )
}
