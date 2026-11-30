import test from 'node:test'
import assert from 'node:assert/strict'
import { normalizeBarcode } from './barcode.js'

test('normalizeBarcode trims and upper-cases scanner input', () => {
  assert.equal(normalizeBarcode(' iu-002931\n'), 'IU-002931')
})

test('normalizeBarcode keeps an empty string empty', () => {
  assert.equal(normalizeBarcode(''), '')
})
