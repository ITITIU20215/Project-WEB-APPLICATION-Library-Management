import { App, Form, InputNumber, Radio } from 'antd'
import { useTranslation } from 'react-i18next'
import { recordPayment } from '../../api/fines.js'
import { useLanguage } from '../../i18n/useLanguage.js'
import { formatMoney } from '../../utils/format.js'
import FineDialog from './FineDialog.jsx'

const METHODS = ['CASH', 'TRANSFER']

// F08: record a cash or transfer payment; the amount starts at what is owed.
export default function RecordPaymentDialog({ fine, onClose, onDone }) {
  const { t } = useTranslation('fines')
  const { lang } = useLanguage()
  const { message } = App.useApp()
  const grouping = new Intl.NumberFormat(lang === 'en' ? 'en-US' : 'vi-VN')

  const submit = async (f, { amount, method }) => {
    await recordPayment(f.id, { amount, method })
    message.success(
      t('payDialog.done', {
        amount: formatMoney(amount, lang),
        member: f.member.fullName,
      }),
    )
    onDone()
  }

  return (
    <FineDialog
      fine={fine}
      title={t('payDialog.title')}
      submitText={t('payDialog.submit')}
      initialValues={(f) => ({ amount: f.outstanding, method: 'CASH' })}
      onSubmit={submit}
      onClose={onClose}
      fieldForCode={{ PAYMENT_EXCEEDS_BALANCE: 'amount' }}
    >
      {(f) => (
        <>
          <Form.Item
            name="amount"
            label={t('payDialog.amount')}
            rules={[
              { required: true, message: t('payDialog.amountRequired') },
              {
                type: 'number',
                max: f.outstanding,
                message: t('payDialog.amountMax', {
                  amount: formatMoney(f.outstanding, lang),
                }),
              },
            ]}
          >
            <InputNumber
              autoFocus
              min={1}
              step={1000}
              precision={0}
              suffix="₫"
              style={{ width: '100%' }}
              formatter={(v) =>
                v === '' || v == null ? '' : grouping.format(v)
              }
              parser={(v) => (v ? Number(String(v).replace(/\D/g, '')) : '')}
              inputMode="numeric"
            />
          </Form.Item>
          <Form.Item name="method" label={t('payDialog.method')}>
            <Radio.Group
              optionType="button"
              options={METHODS.map((m) => ({
                value: m,
                label: t(`method.${m}`),
              }))}
            />
          </Form.Item>
        </>
      )}
    </FineDialog>
  )
}
