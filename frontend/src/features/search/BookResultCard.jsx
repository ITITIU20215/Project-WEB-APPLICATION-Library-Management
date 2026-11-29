import { EnvironmentOutlined, StarFilled } from '@ant-design/icons'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import AvailabilityChip from '../books/AvailabilityChip.jsx'
import BookCover from '../books/BookCover.jsx'
import '../books/books.css'

// One search result. `actions` (Task 15) renders above the stretched link,
// so staff buttons stay clickable.
export default function BookResultCard({ book, categoryName, actions }) {
  const { t } = useTranslation('books')
  const meta = [book.authors?.join(', '), book.publicationYear, categoryName]
    .filter(Boolean)
    .join(' · ')
  return (
    <article className="book-card">
      <BookCover
        title={book.title}
        categoryId={book.categoryId}
        coverUrl={book.coverUrl}
        size={60}
      />
      <div className="book-card__body">
        <Link to={`/books/${book.id}`} className="book-card__title">
          {book.title}
        </Link>
        {meta && (
          <div className="book-card__meta" title={meta}>
            {meta}
          </div>
        )}
        {book.shelfLocation && (
          <div className="book-card__shelf">
            <EnvironmentOutlined aria-hidden="true" />{' '}
            {t('field.shelfValue', { location: book.shelfLocation })}
          </div>
        )}
        <div className="book-card__foot">
          <AvailabilityChip
            available={book.availableCopies}
            total={book.totalCopies}
            waiting={book.waitingCount}
          />
          {book.reviewCount > 0 && (
            <span className="book-card__rating">
              <StarFilled aria-hidden="true" /> {book.averageRating}
            </span>
          )}
        </div>
        {actions && <div className="book-card__actions">{actions}</div>}
      </div>
    </article>
  )
}
