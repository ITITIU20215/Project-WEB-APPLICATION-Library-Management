import test from 'node:test'
import assert from 'node:assert/strict'
import { notificationLink, notificationMessage } from './notificationView.js'

const fmt = (d) => `[${d}]`

test('loan notifications link to My loans and carry the due date', () => {
  const n = {
    type: 'OVERDUE',
    params: { bookTitle: 'Cấu trúc dữ liệu', dueDate: '2026-11-22' },
  }
  assert.equal(notificationLink(n), '/my/loans')
  assert.deepEqual(notificationMessage(n, fmt), {
    key: 'notifications:type.OVERDUE',
    params: { title: 'Cấu trúc dữ liệu', date: '[2026-11-22]' },
  })
  assert.equal(
    notificationMessage({ ...n, type: 'DUE_SOON' }, fmt).key,
    'notifications:type.DUE_SOON',
  )
})

test('hold notifications link to My holds and carry the pickup date', () => {
  const n = {
    type: 'HOLD_READY',
    params: { bookTitle: 'Clean Code', expiresAt: '2026-12-02' },
  }
  assert.equal(notificationLink(n), '/my/reservations')
  assert.deepEqual(notificationMessage(n, fmt).params, {
    title: 'Clean Code',
    date: '[2026-12-02]',
  })
})

test('an unknown type falls back to a generic message and no link', () => {
  const n = { type: 'SOMETHING_NEW', params: {} }
  assert.equal(notificationLink(n), null)
  assert.deepEqual(notificationMessage(n, fmt), {
    key: 'notifications:type.other',
    params: { title: '', date: '' },
  })
})
