import { useState } from 'react'
import { App, Descriptions } from 'antd'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { getCopyByBarcode } from '../../api/inventory.js'
import BarcodeInput from '../../components/BarcodeInput.jsx'
import ContentCard from '../../components/ContentCard.jsx'
import DateText from '../../components/DateText.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import StatusChip from '../../components/StatusChip.jsx'
import { useErrorMessage } from '../../utils/useErrorMessage.js'
import '../../features/desk/desk.css'

// F04 /staff/copies/lookup: scan → book, status and shelf.
export default function CopyLookupPage() {
  const { t } = useTranslation(['desk', 'nav'])
  const { message } = App.useApp()
  const errorMessage = useErrorMessage()
  const [copy, setCopy] = useState(null)

  const onScan = async (code) => {
    try {
      setCopy(await getCopyByBarcode(code))
    } catch (err) {
      // Do not leave the previous copy under a barcode that was not found.
      setCopy(null)
      message.error(errorMessage(err))
      throw err
    }
  }

  return (
    <>
      <PageHeader
        breadcrumb={[t('nav:group.desk'), t('nav:item.copyLookup')]}
        title={t('lookup.title')}
        subtitle={t('lookup.subtitle')}
      />
      <ContentCard>
        <BarcodeInput
          autoFocus
          onScan={onScan}
          placeholder={t('lookup.scan')}
          aria-label={t('lookup.scan')}
        />
      </ContentCard>
      <ContentCard
        title={
          copy ? <span className="desk-barcode">{copy.barcode}</span> : null
        }
      >
        {copy ? (
          <Descriptions
            size="small"
            column={1}
            items={[
              {
                key: 'book',
                label: t('lookup.book'),
                children: (
                  <Link to={`/books/${copy.book.id}`}>{copy.book.title}</Link>
                ),
              },
              {
                key: 'isbn',
                label: t('lookup.isbn'),
                children: (
                  <span className="desk-barcode">{copy.book.isbn ?? '—'}</span>
                ),
              },
              {
                key: 'status',
                label: t('lookup.status'),
                children: <StatusChip kind="copy" status={copy.status} />,
              },
              {
                key: 'location',
                label: t('lookup.location'),
                children: copy.location ?? '—',
              },
              {
                key: 'acquired',
                label: t('lookup.acquired'),
                children: <DateText value={copy.acquiredAt} />,
              },
            ]}
          />
        ) : (
          <p className="desk-hint">{t('lookup.waiting')}</p>
        )}
      </ContentCard>
    </>
  )
}
