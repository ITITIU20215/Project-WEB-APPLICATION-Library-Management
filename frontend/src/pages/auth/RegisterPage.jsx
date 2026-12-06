import { useState } from 'react'
import { Alert, App, Button, Form, Input } from 'antd'
import { Link, Navigate, useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import * as authApi from '../../api/auth.js'
import { useAuth } from '../../context/AuthContext.jsx'
import { postLoginPath } from '../../routes/access.js'
import { toFormFields } from '../../utils/errors.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'
import BrandPanel from './BrandPanel.jsx'
import './auth.css'

export default function RegisterPage() {
  const { t } = useTranslation(['auth', 'errors'])
  const errorMessage = useErrorMessage()
  const { message } = App.useApp()
  const { user, status } = useAuth()
  const navigate = useNavigate()
  const [form] = Form.useForm()
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState(null)

  if (status === 'authenticated' && user)
    return <Navigate to={postLoginPath(user, null)} replace />

  const onFinish = async ({ email, password, fullName, phone }) => {
    setSubmitting(true)
    setError(null)
    try {
      await authApi.register({
        email: email.trim(),
        password,
        fullName: fullName.trim(),
        phone: phone?.trim() || undefined,
      })
      message.success(t('auth:toast.registered'))
      navigate('/login', { replace: true })
    } catch (err) {
      const data = err?.response?.data
      if (err?.response?.status === 400 && data?.fieldErrors?.length) {
        form.setFields(toFormFields(data.fieldErrors))
      } else if (data?.code === 'EMAIL_EXISTS') {
        form.setFields([{ name: 'email', errors: [t('errors:EMAIL_EXISTS')] }])
      } else {
        setError(errorMessage(err))
      }
    } finally {
      // Also after success: if the move to /login is cut short (Back while
      // the login page loads), the form must not stay stuck on loading.
      setSubmitting(false)
    }
  }

  const required = { required: true, message: t('auth:validation.required') }

  return (
    <div className="auth-card">
      <BrandPanel />
      <div className="auth-card__form">
        <h1>{t('auth:register.title')}</h1>
        <p className="auth-card__sub">{t('auth:register.subtitle')}</p>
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
            name="fullName"
            label={t('auth:field.fullName')}
            rules={[required, { max: 150 }]}
          >
            <Input autoComplete="name" />
          </Form.Item>
          <Form.Item
            name="email"
            label={t('auth:field.email')}
            rules={[
              required,
              { type: 'email', message: t('auth:validation.email') },
            ]}
          >
            <Input autoComplete="username" inputMode="email" />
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
          <Form.Item
            name="password"
            label={t('auth:field.password')}
            rules={[
              required,
              { min: 8, message: t('auth:validation.passwordMin') },
            ]}
          >
            <Input.Password autoComplete="new-password" />
          </Form.Item>
          <Form.Item
            name="confirm"
            label={t('auth:field.confirmPassword')}
            dependencies={['password']}
            rules={[
              required,
              ({ getFieldValue }) => ({
                validator: (_, v) =>
                  !v || getFieldValue('password') === v
                    ? Promise.resolve()
                    : Promise.reject(
                        new Error(t('auth:validation.passwordMismatch')),
                      ),
              }),
            ]}
          >
            <Input.Password autoComplete="new-password" />
          </Form.Item>
          <Button type="primary" htmlType="submit" block loading={submitting}>
            {t('auth:register.submit')}
          </Button>
        </Form>
        <div className="auth-card__alt">
          {t('auth:register.hasAccount')}{' '}
          <Link to="/login">{t('auth:register.toLogin')}</Link>
        </div>
      </div>
    </div>
  )
}
