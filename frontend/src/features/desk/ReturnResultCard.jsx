import {
  CheckCircleOutlined,
  ExclamationCircleOutlined,
  InboxOutlined,
} from '@ant-design/icons'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { useLanguage } from '../../i18n/useLanguage.js'
import { tokens } from '../../theme/tokens.js'
import { formatDate, formatMoney } from '../../utils/format.js'
import { returnOutcome } from './deskView.js'
import './desk.css'

// One of: on time / overdue with the fine / now held for the next member.
// `result` is the F06 ReturnResponse plus `location` from the copy lookup.
export default function ReturnResultCard({ result }) {
  const { t } = useTranslation('desk')
  const { lang } = useLanguage()
  const { loan, location } = result
  const outcome = returnOutcome(result)
  const colors = tokens.status[outcome.tone]
  return (
    <div
      className="return-card"
      style={{ borderColor: colors.fg, background: colors.bg }}
      role="status"
    >
      <Link to={`/books/${loan.book.id}`} className="return-card__title">
        {loan.book.title}
      </Link>
      <div className="return-card__meta">
        <span className="desk-barcode">{loan.copy.barcode}</span> ·{' '}
        {t('return.borrower', { name: loan.member.fullName })}
      </div>
      <ul className="return-card__lines" style={{ color: colors.fg }}>
        {outcome.onTime ? (
          <li>
            <CheckCircleOutlined aria-hidden="true" /> {t('return.onTime')}
          </li>
        ) : (
          <li>
            <ExclamationCircleOutlined aria-hidden="true" />{' '}
            {t('return.overdue', {
              due: formatDate(loan.dueDate, lang),
              amount: formatMoney(outcome.fine.amount, lang),
            })}
          </li>
        )}
        <li>
          <InboxOutlined aria-hidden="true" />{' '}
          {outcome.heldFor
            ? t('return.heldFor', { name: outcome.heldFor })
            : location
              ? t('return.toShelf', { location })
              : t('return.toShelfNoLocation')}
        </li>
      </ul>
    </div>
  )
}
