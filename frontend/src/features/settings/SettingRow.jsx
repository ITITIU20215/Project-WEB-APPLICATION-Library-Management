import { useState } from 'react'
import { App, Button, InputNumber } from 'antd'
import { useTranslation } from 'react-i18next'
import { updateSetting } from '../../api/settings.js'
import { useLanguage } from '../../i18n/useLanguage.js'
import { formatDateTime, formatMoney } from '../../utils/format.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'
import { checkValue, isChanged, toApiValue, toNumber } from './settings.js'

const idOf = (key) => key.replaceAll('.', '_')

// One setting: label and help on the left, the input and its Save on the
// right. Remounted (by key) after a save, so the draft starts from the new
// value.
export default function SettingRow({ setting, onSaved }) {
  const { t } = useTranslation('settings')
  const { lang } = useLanguage()
  const { message } = App.useApp()
  const errorMessage = useErrorMessage()
  const saved = toNumber(setting.value)
  const [draft, setDraft] = useState(saved)
  const [error, setError] = useState(null)
  const [saving, setSaving] = useState(false)

  const id = idOf(setting.key)
  const label = setting.known
    ? t(`label.${id}`)
    : (setting.description ?? setting.key)
  const help = setting.known ? t(`help.${id}`) : setting.key
  const money = setting.unit === 'money'
  const grouping = new Intl.NumberFormat(lang === 'vi' ? 'vi-VN' : 'en-US')
  const show = (n) =>
    money
      ? formatMoney(n, lang)
      : setting.unit
        ? `${grouping.format(n)} ${t(`unit.${setting.unit}`, { count: n })}`
        : grouping.format(n)
  const min = toNumber(setting.min)
  const max = toNumber(setting.max)
  const changed = isChanged(setting, draft)

  const errorText = (e) =>
    e.text ??
    t(`error.${e.code}`, {
      min: e.params && show(e.params.min),
      max: e.params && show(e.params.max),
    })

  const save = async () => {
    const problem = checkValue(setting, draft)
    if (problem) return setError(problem)
    if (!changed) return
    setSaving(true)
    try {
      const res = await updateSetting(setting.key, toApiValue(draft))
      message.success(
        t('saved', { label, value: show(toNumber(res.value) ?? draft) }),
      )
      onSaved(res)
    } catch (err) {
      const field = err?.response?.data?.fieldErrors?.find(
        (f) => f.field === 'value',
      )
      if (field) setError({ text: field.message })
      else message.error(errorMessage(err))
      setSaving(false)
    }
  }

  const undo = () => {
    setDraft(saved)
    setError(null)
  }

  const meta = setting.updatedBy?.fullName
    ? t('updatedBy', {
        date: formatDateTime(setting.updatedAt, lang),
        name: setting.updatedBy.fullName,
      })
    : setting.updatedAt
      ? t('updated', { date: formatDateTime(setting.updatedAt, lang) })
      : null

  return (
    <div className="setting-row">
      <div className="setting-row__text">
        <label className="setting-row__label" htmlFor={`setting-${id}`}>
          {label}
        </label>
        <div className="setting-row__help" id={`setting-${id}-help`}>
          {help}
        </div>
        {meta && <div className="setting-row__meta">{meta}</div>}
      </div>
      <div className="setting-row__control">
        <div className="setting-row__input">
          <InputNumber
            id={`setting-${id}`}
            value={draft}
            status={error ? 'error' : undefined}
            suffix={
              setting.unit
                ? t(`unit.${setting.unit}`, { count: draft ?? 0 })
                : undefined
            }
            step={money ? 1000 : 1}
            inputMode={setting.type === 'INT' || money ? 'numeric' : 'decimal'}
            formatter={
              money
                ? (v) => (v === '' || v == null ? '' : grouping.format(v))
                : undefined
            }
            parser={
              money
                ? (v) => (v ? Number(String(v).replace(/\D/g, '')) : '')
                : undefined
            }
            onChange={(v) => {
              setDraft(v)
              setError(null)
            }}
            onPressEnter={save}
            aria-describedby={`setting-${id}-help setting-${id}-hint`}
            aria-invalid={error ? true : undefined}
            style={{ width: '100%' }}
          />
          <div
            id={`setting-${id}-hint`}
            className={
              error
                ? 'setting-row__hint setting-row__hint--error'
                : 'setting-row__hint'
            }
            role={error ? 'alert' : undefined}
          >
            {error
              ? errorText(error)
              : min != null && max != null
                ? t('range', { min: show(min), max: show(max) })
                : null}
          </div>
        </div>
        <div className="setting-row__actions">
          <Button
            type="primary"
            onClick={save}
            loading={saving}
            disabled={!changed}
          >
            {t('save')}
          </Button>
          {changed && <Button onClick={undo}>{t('undo')}</Button>}
        </div>
      </div>
    </div>
  )
}
