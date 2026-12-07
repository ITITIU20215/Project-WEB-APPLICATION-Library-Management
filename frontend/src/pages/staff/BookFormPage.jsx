import { useEffect, useRef, useState } from 'react'
import {
  Alert,
  App,
  Button,
  Col,
  Form,
  Input,
  InputNumber,
  Result,
  Row,
  Select,
  Skeleton,
} from 'antd'
import { useTranslation } from 'react-i18next'
import { Link, useNavigate, useParams } from 'react-router'
import {
  createBook,
  getBook,
  listCategories,
  listPublishers,
  searchAuthors,
  updateBook,
} from '../../api/catalog.js'
import ContentCard from '../../components/ContentCard.jsx'
import ErrorState from '../../components/ErrorState.jsx'
import PageHeader from '../../components/PageHeader.jsx'
import {
  EMPTY_BOOK,
  mergeOptions,
  toBookRequest,
  toFormValues,
} from '../../features/books/bookForm.js'
import { useApi } from '../../hooks/useApi.js'
import { toFormFields } from '../../utils/errors.js'
import { isValidIsbn } from '../../utils/isbn.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'
import './staff.css'

const DEBOUNCE_MS = 300
const LANGUAGES = ['vi', 'en']
const MIN_YEAR = 1450
const URL_RE = /^https?:\/\/\S+$/i

const loadLookups = () =>
  Promise.all([listCategories(), listPublishers()]).then(
    ([categories, publishers]) => ({ categories, publishers }),
  )

// Authors come from GET /authors?q= (up to 50 per search), so the select
// searches on the server and keeps the authors already picked as options.
function AuthorSelect({ id, value, onChange, initial, placeholder }) {
  const [query, setQuery] = useState('')
  const [hits, setHits] = useState([])
  const [picked, setPicked] = useState(initial)
  const latest = useRef(0)

  useEffect(() => {
    const run = ++latest.current
    const timer = setTimeout(() => {
      searchAuthors(query.trim() || undefined)
        .then((list) => {
          if (run === latest.current) setHits(list ?? [])
        })
        .catch(() => {})
    }, DEBOUNCE_MS)
    return () => clearTimeout(timer)
  }, [query])

  return (
    <Select
      id={id}
      mode="multiple"
      showSearch
      filterOption={false}
      onSearch={setQuery}
      placeholder={placeholder}
      value={value}
      options={mergeOptions(picked, hits)}
      onChange={(ids) => {
        const byId = new Map([...picked, ...hits].map((a) => [a.id, a]))
        setPicked(ids.map((i) => byId.get(i)).filter(Boolean))
        setQuery('')
        onChange?.(ids)
      }}
    />
  )
}

function BookForm({ book, lookups }) {
  const { t } = useTranslation(['catalog', 'search', 'common', 'errors'])
  const errorMessage = useErrorMessage()
  const { message } = App.useApp()
  const navigate = useNavigate()
  const [form] = Form.useForm()
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState(null)
  const maxYear = new Date().getFullYear()
  const editing = Boolean(book)

  const onFinish = async (values) => {
    setSubmitting(true)
    setError(null)
    try {
      const body = toBookRequest(values)
      const saved = editing
        ? await updateBook(book.id, body)
        : await createBook(body)
      message.success(
        t(editing ? 'bookForm.saved' : 'bookForm.created', {
          title: saved.title,
        }),
      )
      navigate(`/books/${saved.id}`)
    } catch (err) {
      const data = err?.response?.data
      // The save button is at the bottom of a long form, so bring the
      // message into view (on a phone the ISBN box is a screen away).
      const showOnFields = (fields) => {
        form.setFields(fields)
        form.scrollToField(fields[0].name, { block: 'center' })
      }
      if (err?.response?.status === 400 && data?.fieldErrors?.length) {
        showOnFields(toFormFields(data.fieldErrors))
      } else if (data?.code === 'ISBN_EXISTS') {
        showOnFields([{ name: 'isbn', errors: [errorMessage(err)] }])
      } else {
        setError(errorMessage(err))
        window.scrollTo?.({ top: 0, behavior: 'smooth' })
      }
      setSubmitting(false)
    }
  }

  const required = {
    required: true,
    whitespace: true,
    message: t('bookForm.required'),
  }
  const pickOne = {
    required: true,
    type: 'array',
    min: 1,
    message: t('bookForm.pickOne'),
  }

  return (
    <Form
      form={form}
      layout="vertical"
      requiredMark
      initialValues={book ? toFormValues(book) : EMPTY_BOOK}
      onFinish={onFinish}
    >
      {error && (
        <Alert
          type="error"
          showIcon
          title={error}
          style={{ marginBottom: 16 }}
        />
      )}
      <Row gutter={16}>
        <Col xs={24} lg={12}>
          <ContentCard title={t('bookForm.general')}>
            <Form.Item
              name="isbn"
              label={t('bookForm.isbn')}
              extra={t('bookForm.isbnHelp')}
              rules={[
                required,
                {
                  validator: (_, v) =>
                    !v || isValidIsbn(v)
                      ? Promise.resolve()
                      : Promise.reject(new Error(t('bookForm.invalidIsbn'))),
                },
              ]}
            >
              <Input
                autoComplete="off"
                autoFocus={!editing}
                className="staff-barcode"
              />
            </Form.Item>
            <Form.Item
              name="title"
              label={t('bookForm.title')}
              rules={[required, { max: 255 }]}
            >
              <Input autoComplete="off" />
            </Form.Item>
            <Form.Item
              name="subtitle"
              label={t('bookForm.subtitle')}
              rules={[{ max: 255 }]}
            >
              <Input autoComplete="off" />
            </Form.Item>
            <Form.Item
              name="authorIds"
              label={t('bookForm.authors')}
              rules={[pickOne]}
            >
              <AuthorSelect
                initial={book?.authors ?? []}
                placeholder={t('bookForm.authorsPlaceholder')}
              />
            </Form.Item>
            <Form.Item
              name="categoryIds"
              label={t('bookForm.categories')}
              rules={[pickOne]}
            >
              <Select
                mode="multiple"
                showSearch
                optionFilterProp="label"
                options={mergeOptions(lookups.categories)}
              />
            </Form.Item>
            <Form.Item
              name="description"
              label={t('bookForm.description')}
              rules={[{ max: 5000 }]}
            >
              <Input.TextArea autoSize={{ minRows: 4, maxRows: 12 }} />
            </Form.Item>
          </ContentCard>
        </Col>
        <Col xs={24} lg={12}>
          <ContentCard title={t('bookForm.publishing')}>
            <Form.Item name="publisherId" label={t('bookForm.publisher')}>
              <Select
                allowClear
                showSearch
                optionFilterProp="label"
                placeholder={t('bookForm.noPublisher')}
                options={mergeOptions(lookups.publishers)}
              />
            </Form.Item>
            <Row gutter={12}>
              <Col xs={24} sm={12}>
                <Form.Item
                  name="publicationYear"
                  label={t('bookForm.year')}
                  rules={[
                    {
                      type: 'number',
                      min: MIN_YEAR,
                      max: maxYear,
                      message: t('bookForm.yearRange', { max: maxYear }),
                    },
                  ]}
                >
                  <InputNumber precision={0} style={{ width: '100%' }} />
                </Form.Item>
              </Col>
              <Col xs={24} sm={12}>
                <Form.Item
                  name="pages"
                  label={t('bookForm.pages')}
                  rules={[
                    { type: 'number', min: 1, message: t('bookForm.pagesMin') },
                  ]}
                >
                  <InputNumber precision={0} style={{ width: '100%' }} />
                </Form.Item>
              </Col>
            </Row>
            <Form.Item name="language" label={t('bookForm.language')}>
              <Select
                allowClear
                options={LANGUAGES.map((l) => ({
                  value: l,
                  label: t(`search:language.${l}`),
                }))}
              />
            </Form.Item>
            <Form.Item
              name="coverUrl"
              label={t('bookForm.coverUrl')}
              rules={[{ pattern: URL_RE, message: t('bookForm.invalidUrl') }]}
            >
              <Input autoComplete="off" inputMode="url" />
            </Form.Item>
          </ContentCard>
        </Col>
      </Row>
      <div className="staff-actions">
        <Button type="primary" htmlType="submit" loading={submitting}>
          {t(editing ? 'bookForm.save' : 'bookForm.create')}
        </Button>
        <Link to={editing ? `/books/${book.id}` : '/search'}>
          <Button>{t('common:action.cancel')}</Button>
        </Link>
      </div>
    </Form>
  )
}

// F03 /staff/books/new and /staff/books/:id/edit (Librarian, Admin).
export default function BookFormPage() {
  const { t } = useTranslation(['catalog', 'nav', 'books', 'common'])
  const { id } = useParams()
  const lookups = useApi(loadLookups, [])
  const loaded = useApi(() => (id ? getBook(id) : null), [id])
  const book =
    id && loaded.data && String(loaded.data.id) === id ? loaded.data : null
  const title = t(id ? 'bookForm.editTitle' : 'bookForm.newTitle')
  const crumbs = [t('nav:group.manage'), t('nav:item.books')]

  if (id && loaded.error?.response?.status === 404) {
    return (
      <Result
        status="404"
        title={t('books:detail.notFound')}
        extra={
          <Link to="/search">
            <Button type="primary">{t('common:action.findBooks')}</Button>
          </Link>
        }
      />
    )
  }

  const error = lookups.error ?? (id ? loaded.error : null)
  const ready = lookups.data && (!id || book)

  return (
    <>
      <PageHeader
        breadcrumb={[...crumbs, book ? book.title : title]}
        title={title}
        subtitle={book ? book.title : t('bookForm.newSubtitle')}
      />
      {error ? (
        <ErrorState
          error={error}
          onRetry={() => {
            lookups.reload()
            loaded.reload()
          }}
        />
      ) : ready ? (
        <BookForm key={book?.id ?? 'new'} book={book} lookups={lookups.data} />
      ) : (
        <ContentCard>
          <Skeleton active paragraph={{ rows: 8 }} />
        </ContentCard>
      )}
    </>
  )
}
