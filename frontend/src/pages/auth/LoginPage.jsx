import { useState } from 'react'
import { Alert, App, Button, Checkbox, Form, Input } from 'antd'
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { useAuth } from '../../context/AuthContext.jsx'
import { postLoginPath } from '../../routes/access.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'
import BrandPanel from './BrandPanel.jsx'
import './auth.css'

const isMock =
  import.meta.env.MODE === 'development' || import.meta.env.MODE === 'demo'

const DEMO_ACCOUNTS = [
  { email: 'member@demo.local', role: 'MEMBER' },
  { email: 'librarian@demo.local', role: 'LIBRARIAN' },
  { email: 'admin@demo.local', role: 'ADMIN' },
  { email: 'blocked@demo.local', role: 'MEMBER' },
]

export default function LoginPage() {
  const { t } = useTranslation(['auth', 'nav'])
  const errorMessage = useErrorMessage()
  const { message } = App.useApp()
  const { user, status, login } = useAuth()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const [form] = Form.useForm()
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState(null)
  const redirect = params.get('redirect')

  if (status === 'authenticated' && user)
    return <Navigate to={postLoginPath(user, redirect)} replace />

  const onFinish = async ({ email, password }) => {
    setSubmitting(true)
    setError(null)
    try {
      const u = await login(email.trim(), password)
      navigate(postLoginPath(u, redirect), { replace: true })
    } catch (err) {
      const code = err?.response?.status
      setError(
        code === 401
          ? t('auth:error.invalidCredentials')
          : code === 403
            ? t('auth:error.deactivated')
            : errorMessage(err),
      )
      setSubmitting(false)
    }
  }

  return (
    <div className="auth-card">
      <BrandPanel />
      <div className="auth-card__form">
        <h1>{t('auth:login.title')}</h1>
        <p className="auth-card__sub">{t('auth:login.subtitle')}</p>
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
          initialValues={{ remember: true }}
        >
          <Form.Item
            name="email"
            label={t('auth:field.email')}
            rules={[
              { required: true, message: t('auth:validation.required') },
              { type: 'email', message: t('auth:validation.email') },
            ]}
          >
            <Input autoComplete="username" inputMode="email" />
          </Form.Item>
          <Form.Item
            name="password"
            label={t('auth:field.password')}
            rules={[{ required: true, message: t('auth:validation.required') }]}
          >
            <Input.Password autoComplete="current-password" />
          </Form.Item>
          <div className="auth-card__row">
            <Form.Item name="remember" valuePropName="checked">
              <Checkbox>{t('auth:login.remember')}</Checkbox>
            </Form.Item>
            <Button
              type="link"
              style={{ padding: 0 }}
              onClick={() => message.info(t('auth:login.forgotHint'))}
            >
              {t('auth:login.forgot')}
            </Button>
          </div>
          <Button type="primary" htmlType="submit" block loading={submitting}>
            {t('auth:login.submit')}
          </Button>
        </Form>
        <div className="auth-card__alt">
          {t('auth:login.noAccount')}{' '}
          <Link to="/register">{t('auth:login.toRegister')}</Link>
        </div>
        {isMock && (
          <div className="auth-card__demo">
            <div className="auth-card__demo-title">
              {t('auth:demoAccounts')}
            </div>
            <div className="auth-card__demo-list">
              {DEMO_ACCOUNTS.map((a) => (
                <button
                  key={a.email}
                  type="button"
                  className="auth-card__demo-item"
                  onClick={() => {
                    form.setFieldsValue({
                      email: a.email,
                      password: 'demo1234',
                    })
                    setError(null)
                  }}
                >
                  {a.email}
                  <small>{t(`nav:role.${a.role}`)}</small>
                </button>
              ))}
            </div>
          </div>
        )}
      </div>
    </div>
  )
}
