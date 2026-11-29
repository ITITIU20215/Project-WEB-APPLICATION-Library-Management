import { useEffect, useRef, useState } from 'react'
import { Input } from 'antd'
import { useTranslation } from 'react-i18next'
import { normalizeBarcode } from '../utils/barcode.js'
import { tokens } from '../theme/tokens.js'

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
    try {
      await onScan(code)
    } finally {
      pending.current = false
      setValue('')
      inputRef.current?.focus()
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
