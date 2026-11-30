import { useState } from 'react'
import { App, Button, Skeleton } from 'antd'
import { HeartFilled } from '@ant-design/icons'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { listCategories } from '../../api/catalog.js'
import { listWishlist, removeFromWishlist } from '../../api/wishlist.js'
import ContentCard from '../../components/ContentCard.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import ErrorState from '../../components/ErrorState.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import BookResultCard from '../../features/search/BookResultCard.jsx'
import { useApi } from '../../hooks/useApi.js'
import { tokens } from '../../theme/tokens.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'
import './my.css'

// F12 /my/wishlist: saved books as search cards, each with the heart toggle.
export default function MyWishlistPage() {
  const { t } = useTranslation(['wishlist', 'nav', 'common'])
  const { message } = App.useApp()
  const errorMessage = useErrorMessage()
  const [removing, setRemoving] = useState(null)
  const { data, error, reload } = useApi(() => listWishlist(), [])
  const categories = useApi(() => listCategories().catch(() => []), [])
  const categoryName = (id) => categories.data?.find((c) => c.id === id)?.name

  const onRemove = async (book) => {
    setRemoving(book.id)
    try {
      await removeFromWishlist(book.id)
      message.success(t('removed', { title: book.title }))
      reload()
    } catch (err) {
      message.error(errorMessage(err))
    } finally {
      setRemoving(null)
    }
  }

  let body
  if (error) body = <ErrorState error={error} onRetry={reload} />
  else if (!data) body = <Skeleton active paragraph={{ rows: 4 }} />
  else if (data.length === 0)
    body = (
      <EmptyState
        message={t('empty')}
        action={
          <Link to="/search">
            <Button type="primary">{t('common:action.findBooks')}</Button>
          </Link>
        }
      />
    )
  else
    body = (
      <div className="wish-grid">
        {data.map((book) => (
          <BookResultCard
            key={book.id}
            book={book}
            categoryName={categoryName(book.categoryId)}
            actions={
              <Button
                size="small"
                icon={
                  <HeartFilled style={{ color: tokens.status.danger.fg }} />
                }
                loading={removing === book.id}
                onClick={() => onRemove(book)}
              >
                {t('remove')}
              </Button>
            }
          />
        ))}
      </div>
    )

  return (
    <>
      <PageHeader
        breadcrumb={[t('nav:group.mine'), t('nav:item.wishlist')]}
        title={t('title')}
        subtitle={t('subtitle')}
      />
      <ContentCard>{body}</ContentCard>
    </>
  )
}
