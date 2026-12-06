import { App, Button } from 'antd'
import { DeleteOutlined, EditOutlined } from '@ant-design/icons'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { deleteBook } from '../../api/catalog.js'
import { useConfirmDialog } from '../../components/ConfirmDialog.jsx'
import { useAuth } from '../../context/AuthContext.jsx'
import { isStaff } from '../../routes/access.js'
import { useErrorMessage } from '../../utils/useErrorMessage.js'

// F03 Edit and Delete for staff, on the book page and on each search card.
// A book with copies cannot be deleted (409 BOOK_HAS_COPIES).
export default function StaffBookActions({ book, onDeleted, size }) {
  const { t } = useTranslation(['catalog', 'common'])
  const { role } = useAuth()
  const { message } = App.useApp()
  const errorMessage = useErrorMessage()
  const confirm = useConfirmDialog()
  if (!isStaff(role)) return null

  const remove = () =>
    confirm({
      title: t('bookActions.deleteConfirm', { title: book.title }),
      content: t('bookActions.deleteHint'),
      okText: t('bookActions.delete'),
      okButtonProps: { danger: true },
      onOk: async () => {
        try {
          await deleteBook(book.id)
          message.success(t('bookActions.deleted', { title: book.title }))
          onDeleted?.()
        } catch (err) {
          message.error(errorMessage(err))
        }
      },
    })

  return (
    <>
      <Link to={`/staff/books/${book.id}/edit`}>
        <Button size={size} icon={<EditOutlined />}>
          {t('bookActions.edit')}
        </Button>
      </Link>
      <Button size={size} danger icon={<DeleteOutlined />} onClick={remove}>
        {t('bookActions.delete')}
      </Button>
    </>
  )
}
