import test from 'node:test'
import assert from 'node:assert/strict'
import { coverColor, coverInitials } from './cover.js'
import { tokens } from '../../theme/tokens.js'

test('coverInitials takes the first letters of the first two words', () => {
  assert.equal(coverInitials('Giáo trình Vật lý đại cương A1'), 'GT')
  assert.equal(coverInitials('Clean Code'), 'CC')
  assert.equal(coverInitials('Đại số tuyến tính'), 'ĐS')
})

test('coverInitials skips words that do not start with a letter', () => {
  assert.equal(coverInitials('Introduction to Algorithms (4th ed.)'), 'IT')
  assert.equal(coverInitials('3D Graphics'), 'G')
  assert.equal(coverInitials('  '), '?')
  assert.equal(coverInitials(null), '?')
})

test('coverColor is stable per category and falls back for none', () => {
  assert.equal(coverColor(1), tokens.cover[0])
  assert.equal(coverColor(6), tokens.cover[0])
  assert.equal(coverColor(null), tokens.cover[0])
  assert.notEqual(coverColor(2), coverColor(1))
})
