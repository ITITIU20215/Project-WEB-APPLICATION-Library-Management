import { useEffect, useRef, useState } from 'react'
import { Input } from 'antd'
import { useTranslation } from 'react-i18next'
import { normalizeBarcode } from '../utils/barcode.js'
import { tokens } from '../theme/tokens.js'

/**
 * Enter submits normalizeBarcode(value) to `onScan(code)`; further Enters are
 * ignored while it is pending. `onScan` should display its own errors: a
 * rejection is swallowed here, the value is kept and selected. On success the
 * field is cleared. Focus returns to the field either way.
 */
export default function BarcodeInput({
  onScan,
  autoFocus = false,
  placeholder,
  'aria-label': ariaLabel,
}) {
  const { t } = useTranslation()
  const [value, setValue] = useState('')
  const pending = useRef(false)
  const inputRef = useRef(null)

  useEffect(() => {
    if (autoFocus) inputRef.current?.focus()
  }, [autoFocus])

  async function submit() {
    if (pending.current) return
    const code = normalizeBarcode(value)
    if (!code) return
    pending.current = true
    let ok = false
    try {
      await onScan(code)
      ok = true
    } catch {
      // onScan shows its own error; keep the code so the user can fix it.
    } finally {
      pending.current = false
      if (ok) setValue('')
      inputRef.current?.focus()
      if (!ok) inputRef.current?.select()
    }
  }

  return (
    <Input
      ref={inputRef}
      size="large"
      value={value}
      onChange={(e) => setValue(e.target.value)}
      onPressEnter={submit}
      placeholder={placeholder}
      aria-label={ariaLabel ?? t('common:barcode.label')}
      style={{
        fontFamily: 'ui-monospace, Consolas, monospace',
        border: `2px solid ${tokens.accent}`,
      }}
    />
  )
}
