import test from 'node:test'
import assert from 'node:assert/strict'
import { SIDEBAR_KEY, readCollapsed, writeCollapsed } from './sidebarState.js'

const store = (initial = {}) => {
  const data = { ...initial }
  return {
    data,
    getItem: (k) => data[k] ?? null,
    setItem: (k, v) => {
      data[k] = v
    },
  }
}
const throwing = {
  getItem: () => {
    throw new Error('blocked')
  },
  setItem: () => {
    throw new Error('blocked')
  },
}

test('stored true wins', () => {
  assert.equal(readCollapsed(store({ [SIDEBAR_KEY]: 'true' }), 1280), true)
})
test('stored false wins at narrow width', () => {
  assert.equal(readCollapsed(store({ [SIDEBAR_KEY]: 'false' }), 900), false)
})
test('default by width', () => {
  assert.equal(readCollapsed(store(), 1280), false)
  assert.equal(readCollapsed(store(), 900), true)
})
test('throwing storage falls back to expanded on desktop', () => {
  assert.equal(readCollapsed(throwing, 1280), false)
})
test('writeCollapsed stores and never throws', () => {
  const s = store()
  writeCollapsed(s, true)
  assert.equal(s.data[SIDEBAR_KEY], 'true')
  assert.doesNotThrow(() => writeCollapsed(throwing, true))
})
