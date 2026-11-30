import { useState } from 'react'
import { App } from 'antd'
import { useTranslation } from 'react-i18next'
import { returnCopy } from '../../api/circulation.js'
import { getCopyByBarcode } from '../../api/inventory.js'
import BarcodeInput from '../../components/BarcodeInput.jsx'
import ContentCard from '../../components/ContentCard.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import { returnOutcome } from '../../features/desk/deskView.js'
import ReturnResultCard from '../../features/desk/ReturnResultCard.jsx'
import SessionList from '../../features/desk/SessionList.jsx'
import { useLanguage } from '../../i18n/useLanguage.js'
import { formatMoney } from '../../utils/format.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'
import '../../features/desk/desk.css'

// F06 /desk/return: Enter returns at once; the result card and the session.
export default function ReturnPage() {
  const { t } = useTranslation(['desk', 'nav'])
  const { lang } = useLanguage()
  const { message } = App.useApp()
  const errorMessage = useErrorMessage()
  const [result, setResult] = useState(null)
  const [session, setSession] = useState([])

  const onScan = async (code) => {
    try {
      const [res, copy] = await Promise.all([
        returnCopy(code),
        getCopyByBarcode(code).catch(() => null),
      ])
      const next = { ...res, location: copy?.location ?? null }
      const outcome = returnOutcome(next)
      setResult(next)
      setSession((list) => [
        {
          key: `return-${res.loan.id}`,
          title: res.loan.book.title,
          barcode: res.loan.copy.barcode,
          detail: [
            res.loan.member.fullName,
            outcome.fine && formatMoney(outcome.fine.amount, lang),
            outcome.heldFor && t('return.heldFor', { name: outcome.heldFor }),
          ]
            .filter(Boolean)
            .join(' · '),
          tone: outcome.tone,
        },
        ...list,
      ])
    } catch (err) {
      message.error(errorMessage(err))
      throw err
    }
  }

  return (
    <>
      <PageHeader
        breadcrumb={[t('nav:group.desk'), t('nav:item.return')]}
        title={t('return.title')}
        subtitle={t('return.subtitle')}
      />
      <ContentCard>
        <BarcodeInput
          autoFocus
          onScan={onScan}
          placeholder={t('return.scan')}
          aria-label={t('return.scan')}
        />
      </ContentCard>
      <ContentCard title={t('return.result')}>
        {result ? (
          <ReturnResultCard result={result} />
        ) : (
          <p className="desk-hint">{t('return.waiting')}</p>
        )}
      </ContentCard>
      <SessionList items={session} />
    </>
  )
}
