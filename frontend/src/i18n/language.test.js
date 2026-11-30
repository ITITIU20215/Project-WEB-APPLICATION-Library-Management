import test from 'node:test'
import assert from 'node:assert/strict'
import { getInitialLanguage, persistLanguage, LANG_KEY } from './language.js'

const store = (value) => ({ getItem: () => value, setItem() {} })

test('empty storage gives vi', () => {
  assert.equal(getInitialLanguage(store(null)), 'vi')
})
test('stored en gives en', () => {
  assert.equal(getInitialLanguage(store('en')), 'en')
})
test('stored unsupported language gives vi', () => {
  assert.equal(getInitialLanguage(store('fr')), 'vi')
})
test('throwing getItem gives vi', () => {
  const s = {
    getItem() {
      throw new Error('blocked')
    },
  }
  assert.equal(getInitialLanguage(s), 'vi')
})
test('missing storage gives vi', () => {
  assert.equal(getInitialLanguage(undefined), 'vi')
})
test('persistLanguage writes under LANG_KEY', () => {
  const calls = []
  persistLanguage({ setItem: (k, v) => calls.push([k, v]) }, 'en')
  assert.deepEqual(calls, [[LANG_KEY, 'en']])
})
test('persistLanguage swallows a throwing setItem', () => {
  const s = {
    setItem() {
      throw new Error('quota')
    },
  }
  assert.doesNotThrow(() => persistLanguage(s, 'en'))
})
