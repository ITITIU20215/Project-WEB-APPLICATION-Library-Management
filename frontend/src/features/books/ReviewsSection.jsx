import { useState } from 'react'
import {
  Alert,
  App,
  Avatar,
  Button,
  Form,
  Input,
  Pagination,
  Rate,
  Skeleton,
} from 'antd'
import { DeleteOutlined, EditOutlined } from '@ant-design/icons'
import { useTranslation } from 'react-i18next'
import { Link, useLocation } from 'react-router'
import {
  createReview,
  deleteReview,
  listReviews,
  updateReview,
} from '../../api/reviews.js'
import ContentCard from '../../components/ContentCard.jsx'
import { useConfirmDialog } from '../../components/ConfirmDialog.jsx'
import DateText from '../../components/DateText.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import ErrorState from '../../components/ErrorState.jsx'
import { useAuth } from '../../context/AuthContext.jsx'
import { useApi } from '../../hooks/useApi.js'
import { isStaff } from '../../routes/access.js'
import { tokens } from '../../theme/tokens.js'
import { toFormFields } from '../../utils/errors.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'
import './books.css'

const PAGE_SIZE = 5
// One request of up to 100 covers a book's reviews; F12 pages them server-side.
const FETCH_SIZE = 100

function initials(name = '') {
  const parts = name.trim().split(/\s+/).filter(Boolean)
  if (!parts.length) return '?'
  const text = parts.length === 1 ? parts[0][0] : parts[0][0] + parts.at(-1)[0]
  return text.toUpperCase()
}

function ReviewForm({ bookId, review, onSaved, onCancel }) {
  const { t } = useTranslation('books')
  const { message } = App.useApp()
  const errorMessage = useErrorMessage()
  const [form] = Form.useForm()
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState(null)

  const onFinish = async ({ rating, comment }) => {
    setSaving(true)
    setError(null)
    const body = { rating, comment: comment?.trim() || null }
    try {
      if (review) await updateReview(review.id, body)
      else await createReview(bookId, body)
      message.success(t('reviews.saved'))
      onSaved()
    } catch (err) {
      const fieldErrors = err?.response?.data?.fieldErrors
      if (fieldErrors?.length) form.setFields(toFormFields(fieldErrors))
      else setError(errorMessage(err))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Form
      form={form}
      layout="vertical"
      requiredMark={false}
      initialValues={{
        rating: review?.rating,
        comment: review?.comment ?? '',
      }}
      onFinish={onFinish}
    >
      {error && (
        <Alert
          type="warning"
          showIcon
          title={error}
          style={{ marginBottom: 12 }}
        />
      )}
      <Form.Item
        name="rating"
        label={t('reviews.rating')}
        rules={[{ required: true, message: t('reviews.ratingRequired') }]}
        style={{ marginBottom: 8 }}
      >
        <Rate aria-label={t('reviews.rating')} />
      </Form.Item>
      <Form.Item name="comment" label={t('reviews.comment')}>
        <Input.TextArea
          rows={3}
          maxLength={2000}
          showCount
          placeholder={t('reviews.commentPlaceholder')}
        />
      </Form.Item>
      <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
        <Button type="primary" htmlType="submit" loading={saving}>
          {t(review ? 'reviews.update' : 'reviews.submit')}
        </Button>
        {onCancel && (
          <Button onClick={onCancel} disabled={saving}>
            {t('common:action.cancel')}
          </Button>
        )}
      </div>
    </Form>
  )
}

function ReviewItem({ review, actions }) {
  return (
    <li className="review-item">
      <Avatar style={{ background: tokens.primary, flex: 'none' }}>
        {initials(review.member?.fullName)}
      </Avatar>
      <div className="review-item__body">
        <div className="review-item__head">
          <span className="review-item__name">{review.member?.fullName}</span>
          <Rate disabled value={review.rating} style={{ fontSize: 13 }} />
          <span className="review-item__date">
            <DateText value={review.createdAt} />
          </span>
        </div>
        {review.comment && (
          <p className="review-item__comment">{review.comment}</p>
        )}
        {actions && (
          <div style={{ marginTop: 6, display: 'flex', gap: 4 }}>{actions}</div>
        )}
      </div>
    </li>
  )
}

// F12: average, the member's own review (write / edit / delete), and the list.
export default function ReviewsSection({ bookId }) {
  const { t } = useTranslation(['books', 'common'])
  const { user, role } = useAuth()
  const { message } = App.useApp()
  const errorMessage = useErrorMessage()
  const confirm = useConfirmDialog()
  const { pathname } = useLocation()
  const [page, setPage] = useState(1)
  const [editing, setEditing] = useState(false)
  const { data, error, reload } = useApi(
    () => listReviews(bookId, { size: FETCH_SIZE }),
    [bookId],
  )

  const isMember = role === 'MEMBER'
  const staff = isStaff(role)
  const all = data?.content ?? []
  const mine = isMember ? all.find((r) => r.member?.id === user?.id) : null
  const others = all.filter((r) => r !== mine)
  const shown = others.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE)

  const remove = (review) =>
    confirm({
      title: t('reviews.deleteConfirm'),
      okText: t('reviews.delete'),
      okButtonProps: { danger: true },
      onOk: async () => {
        try {
          await deleteReview(review.id)
          message.success(t('reviews.deleted'))
          setEditing(false)
          reload()
        } catch (err) {
          message.error(errorMessage(err))
        }
      },
    })

  const deleteButton = (review) => (
    <Button
      size="small"
      type="text"
      danger
      icon={<DeleteOutlined />}
      onClick={() => remove(review)}
    >
      {t('reviews.delete')}
    </Button>
  )

  const summary =
    data && data.totalElements > 0 ? (
      <span className="review-summary">
        <Rate
          disabled
          allowHalf
          value={data.averageRating}
          style={{ fontSize: 14 }}
        />
        {t('reviews.average', {
          rating: data.averageRating,
          count: data.totalElements,
        })}
      </span>
    ) : null

  let body
  if (error) body = <ErrorState error={error} onRetry={reload} />
  else if (!data) body = <Skeleton active avatar paragraph={{ rows: 2 }} />
  else
    body = (
      <>
        {isMember && (
          <div className="review-mine">
            <div className="review-mine__title">
              {t(mine ? 'reviews.yours' : 'reviews.write')}
            </div>
            {mine && !editing ? (
              <ul className="review-list">
                <ReviewItem
                  review={mine}
                  actions={
                    <>
                      <Button
                        size="small"
                        type="text"
                        icon={<EditOutlined />}
                        onClick={() => setEditing(true)}
                      >
                        {t('reviews.edit')}
                      </Button>
                      {deleteButton(mine)}
                    </>
                  }
                />
              </ul>
            ) : (
              <ReviewForm
                key={mine?.id ?? 'new'}
                bookId={bookId}
                review={mine}
                onCancel={mine ? () => setEditing(false) : null}
                onSaved={() => {
                  setEditing(false)
                  reload()
                }}
              />
            )}
          </div>
        )}
        {!role && (
          <p style={{ marginTop: 0 }}>
            <Link to={`/login?redirect=${encodeURIComponent(pathname)}`}>
              {t('reviews.loginToReview')}
            </Link>
          </p>
        )}
        {others.length === 0 ? (
          !mine && <EmptyState message={t('reviews.none')} />
        ) : (
          <>
            <ul className="review-list">
              {shown.map((r) => (
                <ReviewItem
                  key={r.id}
                  review={r}
                  actions={staff ? deleteButton(r) : null}
                />
              ))}
            </ul>
            {others.length > PAGE_SIZE && (
              <Pagination
                size="small"
                style={{ marginTop: 8, textAlign: 'right' }}
                current={page}
                pageSize={PAGE_SIZE}
                total={others.length}
                onChange={setPage}
              />
            )}
          </>
        )}
      </>
    )

  return (
    <ContentCard title={t('reviews.title')} extra={summary}>
      {body}
    </ContentCard>
  )
}
