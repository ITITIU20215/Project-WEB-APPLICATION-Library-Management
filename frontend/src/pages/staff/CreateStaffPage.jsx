import { useState } from 'react'
import { Alert, App, Button, Form, Input, Radio } from 'antd'
import { useTranslation } from 'react-i18next'
import { Link, useNavigate } from 'react-router'
import { createStaff } from '../../api/users.js'
import ContentCard from '../../components/ContentCard.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import { toFormFields } from '../../utils/errors.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'
import './staff.css'

const STAFF_ROLES = ['LIBRARIAN', 'ADMIN']
const PASSWORD_RE = /^(?=.*[A-Za-z])(?=.*\d).{8,72}$/

// F02 /staff/users/new (Admin): the new account must change its password.
export default function CreateStaffPage() {
  const { t } = useTranslation(['users', 'nav', 'common', 'errors'])
  const errorMessage = useErrorMessage()
  const { message } = App.useApp()
  const navigate = useNavigate()
  const [form] = Form.useForm()
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState(null)

  const onFinish = async ({
    fullName,
    email,
    phone,
    role,
    temporaryPassword,
  }) => {
    setSubmitting(true)
    setError(null)
    try {
      const created = await createStaff({
        fullName: fullName.trim(),
        email: email.trim(),
        phone: phone?.trim() || undefined,
        role,
        temporaryPassword,
      })
      message.success(t('create.created', { name: created.fullName }))
      navigate(`/staff/users/${created.id}`)
    } catch (err) {
      const data = err?.response?.data
      if (err?.response?.status === 400 && data?.fieldErrors?.length) {
        form.setFields(toFormFields(data.fieldErrors))
      } else if (data?.code === 'EMAIL_EXISTS') {
        form.setFields([{ name: 'email', errors: [t('errors:EMAIL_EXISTS')] }])
      } else {
        setError(errorMessage(err))
      }
      setSubmitting(false)
    }
  }

  const required = {
    required: true,
    whitespace: true,
    message: t('create.required'),
  }

  return (
    <>
      <PageHeader
        breadcrumb={[t('nav:group.system'), t('nav:item.createStaff')]}
        title={t('nav:item.createStaff')}
        subtitle={t('create.subtitle')}
      />
      <ContentCard title={t('create.account')}>
        <div className="staff-form">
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
            initialValues={{ role: 'LIBRARIAN' }}
            onFinish={onFinish}
          >
            <Form.Item
              name="fullName"
              label={t('create.fullName')}
              rules={[required, { max: 150 }]}
            >
              <Input autoComplete="off" autoFocus />
            </Form.Item>
            <Form.Item
              name="email"
              label={t('create.email')}
              rules={[
                required,
                { type: 'email', message: t('create.invalidEmail') },
              ]}
            >
              <Input autoComplete="off" inputMode="email" />
            </Form.Item>
            <Form.Item
              name="phone"
              label={t('create.phone')}
              rules={[
                {
                  pattern: /^[0-9+ ]{8,20}$/,
                  message: t('create.invalidPhone'),
                },
              ]}
            >
              <Input autoComplete="off" inputMode="tel" />
            </Form.Item>
            <Form.Item name="role" label={t('create.role')}>
              <Radio.Group
                style={{ display: 'flex', flexDirection: 'column', gap: 8 }}
                options={STAFF_ROLES.map((r) => ({
                  value: r,
                  label: (
                    <span>
                      {t(`nav:role.${r}`)}
                      <span className="role-option__hint">
                        {t(`create.roleHint.${r}`)}
                      </span>
                    </span>
                  ),
                }))}
              />
            </Form.Item>
            <Form.Item
              name="temporaryPassword"
              label={t('create.password')}
              extra={t('create.passwordHelp')}
              rules={[
                required,
                { pattern: PASSWORD_RE, message: t('create.invalidPassword') },
              ]}
            >
              <Input.Password autoComplete="new-password" />
            </Form.Item>
            <div className="staff-actions">
              <Button type="primary" htmlType="submit" loading={submitting}>
                {t('create.submit')}
              </Button>
              <Link to="/staff/users">
                <Button>{t('common:action.cancel')}</Button>
              </Link>
            </div>
          </Form>
        </div>
      </ContentCard>
    </>
  )
}
