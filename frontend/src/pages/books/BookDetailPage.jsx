import { Button, Col, Descriptions, Result, Row, Skeleton } from 'antd'
import { useTranslation } from 'react-i18next'
import { Link, useNavigate, useParams } from 'react-router'
import { getBook } from '../../api/catalog.js'
import ContentCard from '../../components/ContentCard.jsx'
import ErrorState from '../../components/ErrorState.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import { useAuth } from '../../context/AuthContext.jsx'
import AvailabilityChip from '../../features/books/AvailabilityChip.jsx'
import BookCover from '../../features/books/BookCover.jsx'
import CopiesSection from '../../features/books/CopiesSection.jsx'
import HoldButton from '../../features/books/HoldButton.jsx'
import ReviewsSection from '../../features/books/ReviewsSection.jsx'
import StaffBookActions from '../../features/books/StaffBookActions.jsx'
import WishlistToggle from '../../features/books/WishlistToggle.jsx'
import { useApi } from '../../hooks/useApi.js'
import { isStaff } from '../../routes/access.js'
import '../../features/books/books.css'

const joinLinks = (items) =>
  items.map((item, i) => (
    <span key={item.key}>
      {i > 0 && ', '}
      {item.node}
    </span>
  ))

function DetailSkeleton() {
  return (
    <Row gutter={16}>
      <Col xs={24} md={8} xl={6}>
        <ContentCard>
          <Skeleton active paragraph={{ rows: 4 }} />
        </ContentCard>
      </Col>
      <Col xs={24} md={16} xl={18}>
        <ContentCard>
          <Skeleton active paragraph={{ rows: 6 }} />
        </ContentCard>
      </Col>
    </Row>
  )
}

export default function BookDetailPage() {
  const { t } = useTranslation(['books', 'search', 'nav', 'common'])
  const { id } = useParams()
  const navigate = useNavigate()
  const staff = isStaff(useAuth().role)
  const { data, error, reload } = useApi(() => getBook(id), [id])
  // useApi keeps the previous book while the next one loads.
  const book = data && String(data.id) === String(id) ? data : null

  const breadcrumb = [t('nav:group.find'), t('nav:item.search')]

  if (error?.response?.status === 404) {
    return (
      <Result
        status="404"
        title={t('detail.notFound')}
        extra={
          <Link to="/search">
            <Button type="primary">{t('common:action.findBooks')}</Button>
          </Link>
        }
      />
    )
  }
  if (error) {
    return (
      <>
        <PageHeader breadcrumb={breadcrumb} title={t('search:title')} />
        <ErrorState error={error} onRetry={reload} />
      </>
    )
  }
  if (!book) {
    return (
      <>
        <PageHeader breadcrumb={breadcrumb} title={<Skeleton.Input active />} />
        <DetailSkeleton />
      </>
    )
  }

  const authors = joinLinks(
    book.authors.map((a) => ({
      key: a.id,
      node: (
        <Link to={`/search?q=${encodeURIComponent(a.name)}`}>{a.name}</Link>
      ),
    })),
  )
  const categories = joinLinks(
    book.categories.map((c) => ({
      key: c.id,
      node: <Link to={`/categories/${c.id}`}>{c.name}</Link>,
    })),
  )
  const info = [
    { key: 'authors', label: t('field.authors'), children: authors },
    { key: 'categories', label: t('field.categories'), children: categories },
    book.publisher && {
      key: 'publisher',
      label: t('field.publisher'),
      children: book.publisher.name,
    },
    book.publicationYear && {
      key: 'year',
      label: t('field.year'),
      children: book.publicationYear,
    },
    book.language && {
      key: 'language',
      label: t('field.language'),
      children: t(`search:language.${book.language}`, {
        defaultValue: book.language,
      }),
    },
    book.pages && {
      key: 'pages',
      label: t('field.pages'),
      children: book.pages,
    },
    book.isbn && {
      key: 'isbn',
      label: t('field.isbn'),
      children: <span className="book-isbn">{book.isbn}</span>,
    },
  ].filter(Boolean)

  return (
    <>
      <PageHeader
        breadcrumb={[...breadcrumb, book.title]}
        title={book.title}
        subtitle={book.subtitle ?? book.authors.map((a) => a.name).join(', ')}
        actions={
          <>
            <WishlistToggle key={book.id} bookId={book.id} />
            <HoldButton book={book} onPlaced={reload} />
            <StaffBookActions
              book={book}
              onDeleted={() => navigate('/search', { replace: true })}
            />
          </>
        }
      />

      <Row gutter={16}>
        <Col xs={24} md={8} xl={6}>
          <ContentCard title={t('detail.status')}>
            <div className="book-status">
              <BookCover
                title={book.title}
                categoryId={book.categoryId}
                coverUrl={book.coverUrl}
                size={120}
              />
              <AvailabilityChip
                available={book.availableCopies}
                total={book.totalCopies}
                waiting={book.waitingCount}
              />
              {book.shelfLocation && (
                <span className="book-status__meta">
                  {t('field.shelfValue', { location: book.shelfLocation })}
                </span>
              )}
              {!staff && book.availableCopies === 0 && book.totalCopies > 0 && (
                <p className="book-status__hint">{t('hold.hint')}</p>
              )}
            </div>
          </ContentCard>
        </Col>

        <Col xs={24} md={16} xl={18}>
          <ContentCard title={t('detail.info')}>
            <Descriptions
              size="small"
              column={{ xs: 1, sm: 1, md: 1, lg: 2 }}
              items={info}
            />
          </ContentCard>
          <ContentCard title={t('detail.about')}>
            <p className="book-description">
              {book.description || t('detail.noDescription')}
            </p>
          </ContentCard>
          {staff && <CopiesSection book={book} onChanged={reload} />}
          <ReviewsSection bookId={book.id} />
        </Col>
      </Row>
    </>
  )
}
