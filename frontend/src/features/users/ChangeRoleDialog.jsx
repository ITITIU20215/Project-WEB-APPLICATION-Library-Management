import { useState } from 'react'
import { Alert, App, Modal, Radio } from 'antd'
import { useTranslation } from 'react-i18next'
import { changeRole } from '../../api/users.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'
import { ROLES, isWarning, roleChangeNotes } from './roles.js'

// F02 US-4 (Admin): pick the new role, read what changes, then confirm.
// A refusal (403 SELF_CHANGE, 409 LAST_ADMIN) stays in the dialog.
// Mount it only while open, so each opening starts from the current role.
export default function ChangeRoleDialog({ user, onClose, onChanged }) {
  const { t } = useTranslation(['users', 'nav', 'common'])
  const { message } = App.useApp()
  const errorMessage = useErrorMessage()
  const [next, setNext] = useState(user.role)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState(null)

  const submit = async () => {
    setSaving(true)
    setError(null)
    try {
      await changeRole(user.id, next)
      message.success(
        t('role.changed', {
          name: user.fullName,
          role: t(`nav:role.${next}`),
        }),
      )
      onChanged()
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setSaving(false)
    }
  }

  const notes = roleChangeNotes(user, next)

  return (
    <Modal
      open
      title={t('role.title', { name: user.fullName })}
      okText={t('role.submit')}
      cancelText={t('common:action.cancel')}
      okButtonProps={{
        disabled: next === user.role,
        danger: notes.some(isWarning),
      }}
      confirmLoading={saving}
      onOk={submit}
      onCancel={onClose}
      destroyOnHidden
    >
      <p className="role-dialog__current">
        {t('role.current', { role: t(`nav:role.${user.role}`) })}
      </p>
      <Radio.Group
        className="role-dialog__options"
        value={next}
        onChange={(e) => {
          setNext(e.target.value)
          setError(null)
        }}
        options={ROLES.map((r) => ({
          value: r,
          label: (
            <span>
              {t(`nav:role.${r}`)}
              {r === user.role && (
                <span className="role-dialog__tag">{t('role.currentTag')}</span>
              )}
              <span className="role-option__hint">{t(`role.hint.${r}`)}</span>
            </span>
          ),
        }))}
      />
      {notes.map((note) => (
        <Alert
          key={note}
          className="role-dialog__note"
          type={isWarning(note) ? 'warning' : 'info'}
          showIcon
          title={t(`role.note.${note}`)}
        />
      ))}
      {error && (
        <Alert
          className="role-dialog__note"
          type="error"
          showIcon
          title={error}
        />
      )}
    </Modal>
  )
}
