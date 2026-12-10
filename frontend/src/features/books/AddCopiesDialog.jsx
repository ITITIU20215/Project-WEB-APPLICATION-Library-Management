import { useState } from 'react'
import { Alert, App, Button, Form, Input, Modal } from 'antd'
import { DeleteOutlined, PlusOutlined } from '@ant-design/icons'
import { useTranslation } from 'react-i18next'
import { addCopies } from '../../api/inventory.js'
import { normalizeBarcode } from '../../utils/barcode.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'
import {
  copyFieldErrors,
  firstRepeatedRow,
  MAX_BATCH,
  rowOfBarcode,
  toCopyBatch,
} from './copies.js'

const BARCODE_RE = /^[A-Z0-9-]{3,50}$/

// F04: add a batch of copies. One row per copy; Enter on the last barcode
// adds a row, so a scanner can fill the list. The batch is all or nothing.
export default function AddCopiesDialog({ book, open, onClose, onAdded }) {
  const { t } = useTranslation(['catalog', 'common', 'errors'])
  const errorMessage = useErrorMessage()
  const { message } = App.useApp()
  const [form] = Form.useForm()
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState(null)
  const shelf = book.shelfLocation ?? ''
  const blankRow = () => ({ barcode: '', location: shelf })

  const submit = async ({ copies }) => {
    setError(null)
    const repeated = firstRepeatedRow(copies)
    if (repeated >= 0) {
      form.setFields([
        {
          name: ['copies', repeated, 'barcode'],
          errors: [t('addCopies.repeated')],
        },
      ])
      return
    }
    setSaving(true)
    try {
      const added = await addCopies(book.id, toCopyBatch(copies))
      message.success(t('addCopies.added', { count: added.length }))
      form.resetFields()
      onAdded(added)
    } catch (err) {
      const data = err?.response?.data
      const { fields, rest } = copyFieldErrors(data?.fieldErrors)
      const row = data?.params?.barcode
        ? rowOfBarcode(copies, data.params.barcode)
        : -1
      if (fields.length) form.setFields(fields)
      if (row >= 0)
        form.setFields([
          { name: ['copies', row, 'barcode'], errors: [errorMessage(err)] },
        ])
      else if (!fields.length || rest.length) setError(errorMessage(err))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Modal
      open={open}
      title={t('addCopies.title', { title: book.title })}
      okText={t('addCopies.submit')}
      cancelText={t('common:action.cancel')}
      confirmLoading={saving}
      onOk={() => form.submit()}
      onCancel={() => {
        setError(null)
        onClose()
      }}
      // The form keeps its values while closed: start each opening from one
      // row on the book's current shelf.
      afterOpenChange={(opened) => opened && form.resetFields()}
      destroyOnHidden
      width={560}
    >
      <p className="copies-hint">{t('addCopies.hint', { max: MAX_BATCH })}</p>
      {error && (
        <Alert
          type="error"
          showIcon
          title={error}
          style={{ marginBottom: 12 }}
        />
      )}
      <Form
        form={form}
        layout="vertical"
        requiredMark={false}
        initialValues={{ copies: [blankRow()] }}
        onFinish={submit}
      >
        <Form.List name="copies">
          {(fields, { add, remove }) => (
            <>
              <div className="copies-rows">
                {fields.map((field, i) => (
                  <div key={field.key} className="copies-row">
                    <span className="copies-row__no">{i + 1}</span>
                    <Form.Item
                      name={[field.name, 'barcode']}
                      label={i === 0 ? t('copies.barcode') : null}
                      aria-label={t('copies.barcode')}
                      normalize={(v) => normalizeBarcode(v ?? '')}
                      rules={[
                        { required: true, message: t('addCopies.required') },
                        {
                          pattern: BARCODE_RE,
                          message: t('addCopies.invalidBarcode'),
                        },
                      ]}
                    >
                      <Input
                        className="book-isbn"
                        autoComplete="off"
                        autoFocus={i === fields.length - 1}
                        onPressEnter={(e) => {
                          e.preventDefault()
                          if (
                            i === fields.length - 1 &&
                            fields.length < MAX_BATCH
                          )
                            add(blankRow())
                        }}
                      />
                    </Form.Item>
                    <Form.Item
                      name={[field.name, 'location']}
                      label={i === 0 ? t('copies.location') : null}
                      rules={[{ max: 50 }]}
                    >
                      <Input autoComplete="off" />
                    </Form.Item>
                    <Button
                      type="text"
                      icon={<DeleteOutlined />}
                      aria-label={t('addCopies.removeRow', { n: i + 1 })}
                      disabled={fields.length === 1}
                      onClick={() => remove(field.name)}
                      className={i === 0 ? 'copies-row__remove--first' : ''}
                    />
                  </div>
                ))}
              </div>
              <Button
                type="dashed"
                block
                icon={<PlusOutlined />}
                disabled={fields.length >= MAX_BATCH}
                onClick={() => add(blankRow())}
              >
                {t('addCopies.addRow')}
              </Button>
            </>
          )}
        </Form.List>
      </Form>
    </Modal>
  )
}
