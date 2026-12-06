import test from 'node:test'
import assert from 'node:assert/strict'
import { tokens, contrastRatio } from './tokens.js'

test('palette 4 values from spec 5.1', () => {
  assert.equal(tokens.primary, '#2E3191')
  assert.equal(tokens.pageBg, '#EAF4FB')
  assert.equal(
    tokens.sidebarGradient,
    'linear-gradient(180deg, #167FAD 0%, #2E3191 65%, #1B1F4B 100%)',
  )
})

test('white text on the top of the sidebar gradient passes AA', () => {
  assert.ok(contrastRatio('#FFFFFF', '#167FAD') >= 4.49)
})

test('link and body text are readable', () => {
  assert.ok(contrastRatio(tokens.link, '#FFFFFF') >= 4.5)
  assert.ok(contrastRatio(tokens.text, tokens.pageBg) >= 7)
})

test('accent fails AA on white, so it is never used as text', () => {
  assert.ok(contrastRatio(tokens.accent, '#FFFFFF') < 4.5)
})

test('white cover initials pass AA on every cover colour', () => {
  assert.ok(tokens.cover.length >= 5)
  for (const bg of tokens.cover) {
    assert.ok(contrastRatio('#FFFFFF', bg) >= 4.5, bg)
  }
})

test('chart lines stand out from the white card (3:1 for graphics)', () => {
  for (const c of tokens.chart) {
    assert.ok(contrastRatio(c, '#FFFFFF') >= 3, c)
  }
})

test('status chips pass AA', () => {
  for (const { bg, fg } of Object.values(tokens.status)) {
    assert.ok(contrastRatio(fg, bg) >= 4.5)
  }
})
