import { useEffect, useState } from 'react'
import { Alert, App, Button, Form, Input, Skeleton, Table, Tooltip } from 'antd'
import {
  CheckOutlined,
  CloseOutlined,
  DeleteOutlined,
  EditOutlined,
  PlusOutlined,
} from '@ant-design/icons'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import {
  createAuthor,
  createCategory,
  createPublisher,
  deleteAuthor,
  deleteCategory,
  deletePublisher,
  listCategories,
  listPublishers,
  searchAuthors,
  updateAuthor,
  updateCategory,
  updatePublisher,
} from '../../api/catalog.js'
import { useConfirmDialog } from '../../components/ConfirmDialog.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import ErrorState from '../../components/ErrorState.jsx'
import { useApi } from '../../hooks/useApi.js'
import { toFormFields } from '../../utils/errors.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'
import {
  AUTHOR_LIMIT,
  NEW_ROW,
  RESOURCE_FIELDS,
  filterByName,
  isNameConflict,
  sortByName,
  toCatalogBody,
  toRowValues,
} from './catalog.js'
import './catalog.css'

const DEBOUNCE_MS = 300
const PAGE_SIZE = 20

// Authors are searched on the server (it returns at most 50); categories and
// publishers are short lists filtered here.
const API = {
  authors: {
    list: (q) => searchAuthors(q || undefined),
    serverSearch: true,
    create: createAuthor,
    update: updateAuthor,
    remove: deleteAuthor,
  },
  categories: {
    list: () => listCategories({ withCounts: true }),
    create: createCategory,
    update: updateCategory,
    remove: deleteCategory,
  },
  publishers: {
    list: () => listPublishers(),
    create: createPublisher,
    update: updatePublisher,
    remove: deletePublisher,
  },
}

function useDebounced(value) {
  const [debounced, setDebounced] = useState(value)
  useEffect(() => {
    const timer = setTimeout(() => setDebounced(value), DEBOUNCE_MS)
    return () => clearTimeout(timer)
  }, [value])
  return debounced
}

// One tab of the Catalog page: a list where a row turns into input boxes to
// edit it, and "Add" opens an empty row at the top. Enter saves, Esc cancels.
export default function CatalogTable({ tab }) {
  const { t } = useTranslation(['catalog', 'common'])
  const errorMessage = useErrorMessage()
  const { message } = App.useApp()
  const confirm = useConfirmDialog()
  const [form] = Form.useForm()
  const api = API[tab]
  const { nameMax, extra } = RESOURCE_FIELDS[tab]

  const [query, setQuery] = useState('')
  const serverQuery = useDebounced(api.serverSearch ? query.trim() : '')
  const { data, error, loading, reload } = useApi(
    () => api.list(serverQuery),
    [tab, serverQuery],
  )
  const [editing, setEditing] = useState(null)
  const [saving, setSaving] = useState(false)
  const [page, setPage] = useState(1)

  // Filtering here too gives authors an instant result while the server
  // search is on its way.
  const items = data ? sortByName(filterByName(data, query)) : []
  const rows = editing === NEW_ROW ? [{ id: NEW_ROW }, ...items] : items

  const startEdit = (item) => {
    form.resetFields()
    form.setFieldsValue(toRowValues(tab, item))
    setEditing(item?.id ?? NEW_ROW)
    if (!item) setPage(1)
  }
  const cancel = () => {
    setEditing(null)
    form.resetFields()
  }

  const save = async () => {
    let values
    try {
      values = await form.validateFields()
    } catch {
      return
    }
    const body = toCatalogBody(tab, values)
    setSaving(true)
    try {
      if (editing === NEW_ROW) {
        await api.create(body)
        message.success(t('catalogPage.created', { name: body.name }))
      } else {
        await api.update(editing, body)
        message.success(t('catalogPage.saved', { name: body.name }))
      }
      setEditing(null)
      reload()
    } catch (err) {
      const res = err?.response?.data
      if (res?.fieldErrors?.length)
        form.setFields(toFormFields(res.fieldErrors))
      else if (isNameConflict(res?.code))
        form.setFields([{ name: 'name', errors: [errorMessage(err)] }])
      else message.error(errorMessage(err))
    } finally {
      setSaving(false)
    }
  }

  const remove = (item) =>
    confirm({
      title: t('catalogPage.deleteConfirm', { name: item.name }),
      content: t('catalogPage.deleteHint'),
      okText: t('catalogPage.delete'),
      okButtonProps: { danger: true },
      onOk: async () => {
        try {
          await api.remove(item.id)
          message.success(t('catalogPage.deleted', { name: item.name }))
          reload()
        } catch (err) {
          message.error(errorMessage(err))
        }
      },
    })

  const keys = {
    onPressEnter: (e) => {
      e.preventDefault()
      save()
    },
    onKeyDown: (e) => e.key === 'Escape' && cancel(),
  }
  const isEditing = (row) => row.id === editing

  const columns = [
    {
      key: 'name',
      title: t('catalogPage.col.name'),
      width: extra ? '30%' : undefined,
      render: (_, row) =>
        isEditing(row) ? (
          <Form.Item
            name="name"
            className="catalog-cell"
            rules={[
              {
                required: true,
                whitespace: true,
                message: t('catalogPage.nameRequired'),
              },
              {
                max: nameMax,
                message: t('catalogPage.nameMax', { max: nameMax }),
              },
            ]}
          >
            <Input
              autoFocus
              autoComplete="off"
              aria-label={t('catalogPage.col.name')}
              {...keys}
            />
          </Form.Item>
        ) : tab === 'categories' ? (
          <Link to={`/categories/${row.id}`}>{row.name}</Link>
        ) : (
          row.name
        ),
    },
    extra && {
      key: extra,
      title: t(`catalogPage.col.${extra}`),
      render: (_, row) =>
        isEditing(row) ? (
          <Form.Item name={extra} className="catalog-cell">
            <Input.TextArea
              autoSize={{ minRows: 1, maxRows: 4 }}
              aria-label={t(`catalogPage.col.${extra}`)}
              onKeyDown={(e) => {
                if (e.key === 'Escape') cancel()
                // Enter saves; Shift+Enter starts a new line.
                if (e.key === 'Enter' && !e.shiftKey) {
                  e.preventDefault()
                  save()
                }
              }}
            />
          </Form.Item>
        ) : (
          <span className="catalog-extra">{row[extra] || '—'}</span>
        ),
    },
    tab === 'categories' && {
      key: 'bookCount',
      title: t('catalogPage.col.bookCount'),
      align: 'right',
      width: 100,
      render: (_, row) => (row.id === NEW_ROW ? '' : (row.bookCount ?? 0)),
    },
    {
      key: 'actions',
      title: t('catalogPage.col.actions'),
      width: 120,
      render: (_, row) =>
        isEditing(row) ? (
          <div className="catalog-actions">
            <Button
              size="small"
              type="primary"
              icon={<CheckOutlined />}
              loading={saving}
              onClick={save}
            >
              {t('common:action.save')}
            </Button>
            <Button
              size="small"
              icon={<CloseOutlined />}
              aria-label={t('common:action.cancel')}
              onClick={cancel}
            />
          </div>
        ) : (
          <div className="catalog-actions">
            <Button
              size="small"
              icon={<EditOutlined />}
              aria-label={t('catalogPage.edit', { name: row.name })}
              disabled={saving}
              onClick={() => startEdit(row)}
            />
            <Tooltip
              title={
                row.bookCount
                  ? t('catalogPage.inUse', { count: row.bookCount })
                  : undefined
              }
            >
              <Button
                size="small"
                danger
                icon={<DeleteOutlined />}
                aria-label={t('catalogPage.deleteConfirm', { name: row.name })}
                disabled={Boolean(row.bookCount)}
                onClick={() => remove(row)}
              />
            </Tooltip>
          </div>
        ),
    },
  ].filter(Boolean)

  const toolbar = (
    <div className="catalog-toolbar">
      <Input.Search
        allowClear
        value={query}
        placeholder={t(`catalogPage.search.${tab}`)}
        aria-label={t(`catalogPage.search.${tab}`)}
        onChange={(e) => {
          setQuery(e.target.value)
          setPage(1)
        }}
      />
      <Button
        type="primary"
        icon={<PlusOutlined />}
        disabled={editing === NEW_ROW}
        onClick={() => startEdit(null)}
      >
        {t(`catalogPage.add.${tab}`)}
      </Button>
    </div>
  )

  let body
  if (error) body = <ErrorState error={error} onRetry={reload} />
  else if (!data) body = <Skeleton active paragraph={{ rows: 5 }} />
  else if (rows.length === 0)
    body = (
      <EmptyState
        message={
          query.trim()
            ? t('catalogPage.noMatch', { q: query.trim() })
            : t(`catalogPage.empty.${tab}`)
        }
      />
    )
  else
    body = (
      <Table
        size="small"
        rowKey="id"
        columns={columns}
        dataSource={rows}
        loading={loading && !saving}
        rowClassName={(row) => (isEditing(row) ? 'catalog-row--editing' : '')}
        scroll={{ x: 'max-content' }}
        pagination={{
          current: page,
          pageSize: PAGE_SIZE,
          onChange: setPage,
          hideOnSinglePage: true,
          showSizeChanger: false,
        }}
      />
    )

  return (
    <>
      {toolbar}
      {api.serverSearch && data?.length >= AUTHOR_LIMIT && (
        <Alert
          type="info"
          showIcon
          className="catalog-limit"
          title={t('catalogPage.authorsLimit', { count: AUTHOR_LIMIT })}
        />
      )}
      <Form form={form} component={false}>
        {body}
      </Form>
    </>
  )
}
