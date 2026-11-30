import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const dir = path.dirname(fileURLToPath(import.meta.url))
const list = (lang) =>
  fs
    .readdirSync(path.join(dir, lang))
    .filter((f) => f.endsWith('.json'))
    .sort()
const read = (lang, file) =>
  JSON.parse(fs.readFileSync(path.join(dir, lang, file), 'utf8'))

function flatten(obj, prefix = '') {
  return Object.entries(obj).flatMap(([k, v]) =>
    v !== null && typeof v === 'object'
      ? flatten(v, `${prefix}${k}.`)
      : [[`${prefix}${k}`, v]],
  )
}

test('vi and en have the same namespace files', () => {
  assert.deepEqual(list('vi'), list('en'))
  assert.ok(list('vi').length > 0)
})

for (const file of list('vi')) {
  test(`${file}: same keys, no empty values`, () => {
    const vi = flatten(read('vi', file))
    const en = flatten(read('en', file))
    assert.deepEqual(vi.map(([k]) => k).sort(), en.map(([k]) => k).sort())
    for (const [k, v] of [...vi, ...en]) {
      assert.equal(typeof v, 'string', `${file} ${k} is not a string`)
      assert.notEqual(v.trim(), '', `${file} ${k} is empty`)
    }
  })
}
