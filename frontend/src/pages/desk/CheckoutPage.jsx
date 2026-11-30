import { useState } from 'react'
import { Alert, App, Button, Col, Row } from 'antd'
import { useTranslation } from 'react-i18next'
import { getBook } from '../../api/catalog.js'
import { checkout } from '../../api/circulation.js'
import { getCopyByBarcode } from '../../api/inventory.js'
import { listSettings } from '../../api/settings.js'
import BarcodeInput from '../../components/BarcodeInput.jsx'
import ContentCard from '../../components/ContentCard.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import StatusChip from '../../components/StatusChip.jsx'
import BookCover from '../../features/books/BookCover.jsx'
import { canCheckOutCopy } from '../../features/desk/deskView.js'
import MemberPicker from '../../features/desk/MemberPicker.jsx'
import SessionList from '../../features/desk/SessionList.jsx'
import { settingValue } from '../../features/my/memberStats.js'
import { useApi } from '../../hooks/useApi.js'
import { useLanguage } from '../../i18n/useLanguage.js'
import { formatDate } from '../../utils/format.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'
import '../../features/desk/desk.css'

function CopyPreview({ preview, periodDays, confirming, onConfirm, onCancel }) {
  const { t } = useTranslation(['desk', 'books'])
  const { copy, book } = preview
  const lendable = canCheckOutCopy(copy)
  return (
    <div className="copy-preview">
      <BookCover
        title={copy.book.title}
        categoryId={book?.categoryId}
        coverUrl={book?.coverUrl}
        size={56}
      />
      <div className="copy-preview__body">
        <span className="copy-preview__title">{copy.book.title}</span>
        <span className="copy-preview__meta">
          <span className="desk-barcode">{copy.barcode}</span>
          {copy.location &&
            ` · ${t('books:field.shelfValue', { location: copy.location })}`}
        </span>
        <span>
          <StatusChip kind="copy" status={copy.status} />
        </span>
        {lendable && periodDays != null && (
          <span className="copy-preview__meta">
            {t('checkout.dueIn', { count: periodDays })}
          </span>
        )}
        {copy.status === 'ON_HOLD' && (
          <span className="copy-preview__meta">{t('checkout.heldNote')}</span>
        )}
        {!lendable && (
          <Alert
            type="warning"
            showIcon
            title={t('checkout.notLendable')}
            style={{ marginTop: 4 }}
          />
        )}
        <div className="copy-preview__actions">
          <Button
            type="primary"
            autoFocus
            disabled={!lendable}
            loading={confirming}
            onClick={onConfirm}
          >
            {t('checkout.confirm')}
          </Button>
          <Button onClick={onCancel} disabled={confirming}>
            {t('checkout.cancel')}
          </Button>
        </div>
      </div>
    </div>
  )
}

// F06 /desk/checkout: member → scan → confirm, with the session below.
export default function CheckoutPage() {
  const { t } = useTranslation(['desk', 'nav'])
  const { lang } = useLanguage()
  const { message } = App.useApp()
  const errorMessage = useErrorMessage()
  const settings = useApi(() => listSettings(), [])
  const [member, setMember] = useState(null)
  const [preview, setPreview] = useState(null)
  const [confirming, setConfirming] = useState(false)
  const [session, setSession] = useState([])
  const [refreshKey, setRefreshKey] = useState(0)
  const [scanKey, setScanKey] = useState(0)

  const maxLoans = settingValue(settings.data, 'loan.max.active', null)
  const periodDays = settingValue(settings.data, 'loan.period.days', null)

  const onScan = async (code) => {
    try {
      const copy = await getCopyByBarcode(code)
      const book = await getBook(copy.book.id).catch(() => null)
      setPreview({ copy, book })
    } catch (err) {
      message.error(errorMessage(err))
      throw err
    }
  }

  const resetScan = () => {
    setPreview(null)
    setScanKey((k) => k + 1)
  }

  const onConfirm = async () => {
    if (confirming) return
    setConfirming(true)
    try {
      const loan = await checkout({
        memberId: member.id,
        barcode: preview.copy.barcode,
      })
      const date = formatDate(loan.dueDate, lang)
      message.success(t('checkout.done', { title: loan.book.title, date }))
      setSession((list) => [
        {
          key: `loan-${loan.id}`,
          title: loan.book.title,
          barcode: loan.copy.barcode,
          detail: t('checkout.sessionItem', {
            member: loan.member.fullName,
            date,
          }),
          tone: 'success',
        },
        ...list,
      ])
      setRefreshKey((k) => k + 1)
      resetScan()
    } catch (err) {
      message.error(errorMessage(err))
      setRefreshKey((k) => k + 1)
    } finally {
      setConfirming(false)
    }
  }

  return (
    <>
      <PageHeader
        breadcrumb={[t('nav:group.desk'), t('nav:item.checkout')]}
        title={t('checkout.title')}
        subtitle={t('checkout.subtitle')}
      />
      <Row gutter={16}>
        <Col xs={24} lg={10}>
          <ContentCard title={t('member.step')}>
            <MemberPicker
              member={member}
              maxLoans={maxLoans}
              refreshKey={refreshKey}
              onChange={(m) => {
                setMember(m)
                resetScan()
              }}
            />
          </ContentCard>
        </Col>
        <Col xs={24} lg={14}>
          <ContentCard title={t('checkout.step')}>
            {member ? (
              <>
                <BarcodeInput
                  key={scanKey}
                  autoFocus
                  onScan={onScan}
                  placeholder={t('checkout.scan')}
                  aria-label={t('checkout.scan')}
                />
                {preview && (
                  <CopyPreview
                    preview={preview}
                    periodDays={periodDays}
                    confirming={confirming}
                    onConfirm={onConfirm}
                    onCancel={resetScan}
                  />
                )}
              </>
            ) : (
              <p className="desk-hint">{t('checkout.pickFirst')}</p>
            )}
          </ContentCard>
        </Col>
      </Row>
      <SessionList items={session} />
    </>
  )
}
