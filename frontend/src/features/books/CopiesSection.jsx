import { useState } from 'react'
import {
  App,
  Button,
  Dropdown,
  Form,
  Input,
  Modal,
  Skeleton,
  Table,
} from 'antd'
import {
  DeleteOutlined,
  DownOutlined,
  EditOutlined,
  PlusOutlined,
} from '@ant-design/icons'
import { useTranslation } from 'react-i18next'
import {
  changeCopyStatus,
  deleteCopy,
  listCopies,
  updateCopy,
} from '../../api/inventory.js'
import { useConfirmDialog } from '../../components/ConfirmDialog.jsx'
import ContentCard from '../../components/ContentCard.jsx'
import DateText from '../../components/DateText.jsx'
import EmptyState from '../../components/EmptyState.jsx'
import ErrorState from '../../components/ErrorState.jsx'
import StatusChip from '../../components/StatusChip.jsx'
import { useApi } from '../../hooks/useApi.js'
import { toFormFields } from '../../utils/errors.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'
import AddCopiesDialog from './AddCopiesDialog.jsx'
import { manualStatuses, sortCopies } from './copies.js'
import './books.css'

function LocationDialog({ copy, onClose, onSaved }) {
  const { t } = useTranslation(['catalog', 'common'])
  const errorMessage = useErrorMessage()
  const { message } = App.useApp()
  const [form] = Form.useForm()
  const [saving, setSaving] = useState(false)

  const submit = async ({ location }) => {
    setSaving(true)
    try {
      await updateCopy(copy.id, { location: location?.trim() || null })
      message.success(t('copies.locationSaved', { barcode: copy.barcode }))
      onSaved()
    } catch (err) {
      const fe = err?.response?.data?.fieldErrors
      if (fe?.length) form.setFields(toFormFields(fe))
      else message.error(errorMessage(err))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Modal
      open
      title={t('copies.editLocation', { barcode: copy.barcode })}
      okText={t('common:action.save')}
      cancelText={t('common:action.cancel')}
      confirmLoading={saving}
      onOk={() => form.submit()}
      onCancel={onClose}
      destroyOnHidden
    >
      <Form
        form={form}
        layout="vertical"
        initialValues={{ location: copy.location ?? '' }}
        onFinish={submit}
      >
        <Form.Item
          name="location"
          label={t('copies.location')}
          extra={t('copies.locationHelp')}
          rules={[{ max: 50 }]}
        >
          <Input autoComplete="off" autoFocus />
        </Form.Item>
      </Form>
    </Modal>
  )
}

// F04 on the book page (staff): the copies of one book and what staff can do
// with each. onChanged lets the page refresh the availability numbers.
export default function CopiesSection({ book, onChanged }) {
  const { t } = useTranslation(['catalog', 'common'])
  const errorMessage = useErrorMessage()
  const { message } = App.useApp()
  const confirm = useConfirmDialog()
  const { data, error, loading, reload } = useApi(
    () => listCopies(book.id),
    [book.id],
  )
  const [adding, setAdding] = useState(false)
  const [editing, setEditing] = useState(null)

  const refresh = () => {
    reload()
    onChanged?.()
  }

  const setStatus = (copy, status) =>
    confirm({
      title: t('copies.statusConfirm', {
        barcode: copy.barcode,
        status: t(`common:status.copy.${status}`),
      }),
      content: status === 'WITHDRAWN' ? t('copies.withdrawHint') : undefined,
      okButtonProps: { danger: status !== 'AVAILABLE' },
      onOk: async () => {
        try {
          await changeCopyStatus(copy.id, status)
          message.success(t('copies.statusChanged', { barcode: copy.barcode }))
          refresh()
        } catch (err) {
          message.error(errorMessage(err))
        }
      },
    })

  const remove = (copy) =>
    confirm({
      title: t('copies.deleteConfirm', { barcode: copy.barcode }),
      content: t('copies.deleteHint'),
      okText: t('copies.delete'),
      okButtonProps: { danger: true },
      onOk: async () => {
        try {
          await deleteCopy(copy.id)
          message.success(t('copies.deleted', { barcode: copy.barcode }))
          refresh()
        } catch (err) {
          message.error(errorMessage(err))
        }
      },
    })

  const columns = [
    {
      key: 'barcode',
      title: t('copies.barcode'),
      dataIndex: 'barcode',
      render: (v) => <span className="book-isbn">{v}</span>,
    },
    {
      key: 'status',
      title: t('copies.status'),
      dataIndex: 'status',
      render: (s) => <StatusChip kind="copy" status={s} />,
    },
    {
      key: 'location',
      title: t('copies.location'),
      dataIndex: 'location',
      render: (v) => v ?? '—',
    },
    {
      key: 'acquiredAt',
      title: t('copies.acquiredAt'),
      dataIndex: 'acquiredAt',
      render: (v) => <DateText value={v} />,
    },
    {
      key: 'actions',
      title: t('copies.actions'),
      render: (_, copy) => {
        const next = manualStatuses(copy.status)
        return (
          <div className="copies-actions">
            <Dropdown
              disabled={next.length === 0}
              trigger={['click']}
              menu={{
                items: next.map((s) => ({
                  key: s,
                  label: t(`common:status.copy.${s}`),
                  danger: s !== 'AVAILABLE',
                })),
                onClick: ({ key }) => setStatus(copy, key),
              }}
            >
              <Button size="small">
                {t('copies.changeStatus')} <DownOutlined />
              </Button>
            </Dropdown>
            <Button
              size="small"
              icon={<EditOutlined />}
              aria-label={t('copies.editLocation', { barcode: copy.barcode })}
              onClick={() => setEditing(copy)}
            />
            <Button
              size="small"
              danger
              icon={<DeleteOutlined />}
              aria-label={t('copies.deleteConfirm', { barcode: copy.barcode })}
              onClick={() => remove(copy)}
            />
          </div>
        )
      },
    },
  ]

  let body
  if (error) body = <ErrorState error={error} onRetry={reload} />
  else if (!data) body = <Skeleton active paragraph={{ rows: 3 }} />
  else if (data.length === 0)
    body = (
      <EmptyState
        message={t('copies.empty')}
        action={
          <Button
            type="primary"
            icon={<PlusOutlined />}
            onClick={() => setAdding(true)}
          >
            {t('copies.add')}
          </Button>
        }
      />
    )
  else
    body = (
      <Table
        size="small"
        rowKey="id"
        columns={columns}
        dataSource={sortCopies(data)}
        loading={loading}
        pagination={false}
        scroll={{ x: 'max-content' }}
      />
    )

  return (
    <ContentCard
      title={
        data
          ? t('copies.titleCount', { count: data.length })
          : t('copies.title')
      }
      extra={
        data?.length ? (
          <Button
            size="small"
            icon={<PlusOutlined />}
            onClick={() => setAdding(true)}
          >
            {t('copies.add')}
          </Button>
        ) : null
      }
    >
      {body}
      <AddCopiesDialog
        book={book}
        open={adding}
        onClose={() => setAdding(false)}
        onAdded={() => {
          setAdding(false)
          refresh()
        }}
      />
      {editing && (
        <LocationDialog
          copy={editing}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null)
            refresh()
          }}
        />
      )}
    </ContentCard>
  )
}
