import test from 'node:test'
import assert from 'node:assert/strict'
import {
  copyFieldErrors,
  firstRepeatedRow,
  manualStatuses,
  rowOfBarcode,
  sortCopies,
  toCopyBatch,
} from './copies.js'

test('manualStatuses follows F04 BR-3', () => {
  assert.deepEqual(manualStatuses('AVAILABLE'), [
    'DAMAGED',
    'WITHDRAWN',
    'LOST',
  ])
  assert.deepEqual(manualStatuses('DAMAGED'), ['AVAILABLE'])
  assert.deepEqual(manualStatuses('ON_LOAN'), ['LOST'])
  assert.deepEqual(manualStatuses('ON_HOLD'), [])
  assert.deepEqual(manualStatuses('LOST'), [])
  assert.deepEqual(manualStatuses('WITHDRAWN'), [])
})

test('toCopyBatch keeps one item per row, cleans barcodes and blank shelves', () => {
  assert.deepEqual(
    toCopyBatch([
      { barcode: ' iu-0001 ', location: ' A-1 ' },
      { barcode: 'IU-0002', location: '  ' },
      { barcode: '' },
    ]),
    [
      { barcode: 'IU-0001', location: 'A-1' },
      { barcode: 'IU-0002', location: null },
      { barcode: '', location: null },
    ],
  )
})

test('firstRepeatedRow finds the second row with the same barcode', () => {
  const rows = [{ barcode: 'a-1' }, { barcode: '' }, { barcode: 'A-1 ' }]
  assert.equal(firstRepeatedRow(rows), 2)
  assert.equal(firstRepeatedRow([{ barcode: 'A' }, { barcode: 'B' }]), -1)
  assert.equal(firstRepeatedRow([{ barcode: '' }, { barcode: '' }]), -1)
})

test('rowOfBarcode matches without case or spaces', () => {
  assert.equal(rowOfBarcode([{ barcode: 'x' }, { barcode: 'iu-9' }], 'IU-9'), 1)
  assert.equal(rowOfBarcode([{ barcode: 'x' }], 'IU-9'), -1)
})

test('copyFieldErrors maps copies[i].field to the form list', () => {
  assert.deepEqual(
    copyFieldErrors([
      { field: 'copies[1].barcode', message: 'bad' },
      { field: 'copies[0].location', message: 'long' },
      { field: 'copies', message: 'must have 1 to 50 items' },
    ]),
    {
      fields: [
        { name: ['copies', 1, 'barcode'], errors: ['bad'] },
        { name: ['copies', 0, 'location'], errors: ['long'] },
      ],
      rest: [{ field: 'copies', message: 'must have 1 to 50 items' }],
    },
  )
})

test('sortCopies puts available copies first, then by barcode', () => {
  const sorted = sortCopies([
    { barcode: 'B', status: 'WITHDRAWN' },
    { barcode: 'C', status: 'AVAILABLE' },
    { barcode: 'A', status: 'ON_LOAN' },
    { barcode: 'A', status: 'AVAILABLE' },
  ])
  assert.deepEqual(
    sorted.map((c) => `${c.status}:${c.barcode}`),
    ['AVAILABLE:A', 'AVAILABLE:C', 'ON_LOAN:A', 'WITHDRAWN:B'],
  )
})
