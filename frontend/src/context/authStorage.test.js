import test from 'node:test'
import assert from 'node:assert/strict'
import { AUTH_KEY, readStoredAuth, writeStoredAuth } from './authStorage.js'

const memory = () => {
  const m = new Map()
  return {
    getItem: (k) => (m.has(k) ? m.get(k) : null),
    setItem: (k, v) => m.set(k, v),
    removeItem: (k) => m.delete(k),
  }
}

test('malformed JSON gives null', () => {
  const s = memory()
  s.setItem(AUTH_KEY, '{nope')
  assert.equal(readStoredAuth(s), null)
})

test('throwing storage gives null', () => {
  const s = {
    getItem() {
      throw new Error('blocked')
    },
  }
  assert.equal(readStoredAuth(s), null)
  assert.doesNotThrow(() =>
    writeStoredAuth(
      {
        setItem() {
          throw new Error('x')
        },
      },
      { token: 't', user: {} },
    ),
  )
})

test('missing token gives null', () => {
  const s = memory()
  s.setItem(AUTH_KEY, JSON.stringify({ user: {} }))
  assert.equal(readStoredAuth(s), null)
})

test('round trip and clear', () => {
  const s = memory()
  const auth = { token: 'mock.u1', user: { id: 'u1', role: 'MEMBER' } }
  writeStoredAuth(s, auth)
  assert.deepEqual(readStoredAuth(s), auth)
  writeStoredAuth(s, null)
  assert.equal(readStoredAuth(s), null)
})
