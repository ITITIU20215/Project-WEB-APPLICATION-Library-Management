import test from 'node:test'
import assert from 'node:assert/strict'
import {
  formatDate,
  formatDateTime,
  formatMoney,
  libraryToday,
  pinLibraryToday,
} from './format.js'

test('libraryToday is the Vietnam calendar day, not the UTC one', () => {
  assert.equal(libraryToday(new Date('2026-11-28T18:30:00Z')), '2026-11-29')
  assert.equal(libraryToday(new Date('2026-11-28T16:59:00Z')), '2026-11-28')
})

test('a pinned today (mock modes) wins unless a time is passed', () => {
  pinLibraryToday('2026-11-29')
  try {
    assert.equal(libraryToday(), '2026-11-29')
    assert.equal(libraryToday(new Date('2026-12-06T03:00:00Z')), '2026-12-06')
  } finally {
    pinLibraryToday(null)
  }
  assert.match(libraryToday(), /^\d{4}-\d{2}-\d{2}$/)
})

const IRREGULAR = new RegExp('[\u202f\u00a0]', 'g')
const norm = (s) => s.replace(IRREGULAR, ' ')

test('formatDate shows the Vietnam calendar day for timestamps', () => {
  assert.equal(norm(formatDate('2026-11-28T18:30:00Z', 'vi')), '29/11/2026')
  assert.equal(norm(formatDate('2026-11-28T18:30:00Z', 'en')), '29 Nov 2026')
})

test('formatDate does not shift date-only strings', () => {
  assert.equal(norm(formatDate('2026-12-13', 'vi')), '13/12/2026')
  assert.equal(norm(formatDate('2026-12-13', 'en')), '13 Dec 2026')
})

test('formatDateTime uses the library time zone', () => {
  assert.equal(
    norm(formatDateTime('2026-11-29T02:00:00Z', 'vi')),
    '29/11/2026 09:00',
  )
})

test('formatMoney formats VND per language', () => {
  assert.equal(norm(formatMoney(35000, 'vi')), '35.000 ₫')
  assert.equal(norm(formatMoney('35000.00', 'vi')), '35.000 ₫')
  assert.equal(norm(formatMoney(35000, 'en')), '₫35,000')
})

test('zone-less timestamps are treated as UTC', () => {
  assert.equal(
    norm(formatDateTime('2026-11-29T02:00:00', 'vi')),
    '29/11/2026 09:00',
  )
  assert.equal(norm(formatDate('2026-11-28T18:30:00', 'vi')), '29/11/2026')
  assert.equal(
    norm(formatDateTime('2026-11-29T02:00:00.123456', 'vi')),
    '29/11/2026 09:00',
  )
})

test('timestamps with an explicit offset keep it', () => {
  assert.equal(
    norm(formatDateTime('2026-11-29T09:00:00+07:00', 'vi')),
    '29/11/2026 09:00',
  )
})
