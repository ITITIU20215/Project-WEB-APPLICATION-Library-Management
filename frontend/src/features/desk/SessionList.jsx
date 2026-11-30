import { useTranslation } from 'react-i18next'
import ContentCard from '../../components/ContentCard.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import { tokens } from '../../theme/tokens.js'
import './desk.css'

// What happened at this desk since the page opened, newest first.
// items: [{ key, title, barcode, detail, tone: 'success'|'danger'|'info' }]
export default function SessionList({ items }) {
  const { t } = useTranslation('desk')
  return (
    <ContentCard title={`${t('session.title')} (${items.length})`}>
      {items.length === 0 ? (
        <EmptyState message={t('session.empty')} />
      ) : (
        <ol className="session-list">
          {items.map((item) => (
            <li key={item.key} className="session-item">
              <span
                className="session-item__dot"
                style={{
                  background: tokens.status[item.tone]?.fg ?? tokens.muted,
                }}
                aria-hidden="true"
              />
              <div className="session-item__body">
                <span className="session-item__title">{item.title}</span>
                <span className="session-item__meta">
                  <span className="desk-barcode">{item.barcode}</span>
                  {item.detail && ` · ${item.detail}`}
                </span>
              </div>
            </li>
          ))}
        </ol>
      )}
    </ContentCard>
  )
}
