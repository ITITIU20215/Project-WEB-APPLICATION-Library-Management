import { useState } from 'react'
import { App, Button } from 'antd'
import { DownloadOutlined } from '@ant-design/icons'
import { useTranslation } from 'react-i18next'
import { downloadCsv, toCsv } from '../../utils/csv.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'

// F10 BR-7: loads the rows (every page, for paged reports), then saves them
// as a CSV file. `loadRows` returns the rows; `columns` as in toCsv.
export default function CsvButton({ loadRows, columns, filename, disabled }) {
  const { t } = useTranslation('reports')
  const { message } = App.useApp()
  const errorMessage = useErrorMessage()
  const [busy, setBusy] = useState(false)

  const run = async () => {
    setBusy(true)
    try {
      const rows = await loadRows()
      if (rows.length === 0) {
        message.info(t('csv.empty'))
        return
      }
      downloadCsv(filename, toCsv(rows, columns))
      message.success(t('csv.done', { name: filename }))
    } catch (err) {
      message.error(errorMessage(err))
    } finally {
      setBusy(false)
    }
  }

  return (
    <Button
      icon={<DownloadOutlined />}
      loading={busy}
      disabled={disabled}
      onClick={run}
    >
      {t('csv.export')}
    </Button>
  )
}
