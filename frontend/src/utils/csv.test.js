import test from 'node:test'
import assert from 'node:assert/strict'
import { csvFileName, toCsv } from './csv.js'

const BOM = String.fromCharCode(0xfeff)

const AB = [
  { key: 'a', header: 'A' },
  { key: 'b', header: 'B' },
]

test('starts with a BOM, joins rows with CRLF and quotes special cells', () => {
  assert.equal(
    toCsv([{ a: 'x,y', b: 'say "hi"' }], AB),
    `${BOM}A,B\r\n"x,y","say ""hi"""`,
  )
  assert.equal(
    toCsv([{ a: 'line\none', b: 1 }], AB),
    `${BOM}A,B\r\n"line\none",1`,
  )
})

test('a missing or null value is an empty cell', () => {
  assert.equal(
    toCsv([{ a: 'x' }, { a: null, b: 0 }], AB),
    `${BOM}A,B\r\nx,\r\n,0`,
  )
})

test('no rows gives the header line only', () => {
  assert.equal(toCsv([], AB), `${BOM}A,B`)
  assert.equal(toCsv([], AB).charCodeAt(0), 0xfeff)
})

test('a column can read a nested value', () => {
  const columns = [
    { header: 'Tên', value: (r) => r.member.fullName },
    { key: 'loanCount', header: 'Số lượt' },
  ]
  assert.equal(
    toCsv([{ member: { fullName: 'Trần Minh Anh' }, loanCount: 3 }], columns),
    `${BOM}Tên,Số lượt\r\nTrần Minh Anh,3`,
  )
})

test('text that a spreadsheet would run as a formula is kept as text', () => {
  const rows = [
    { a: '=1+2', b: '@SUM(A1)' },
    { a: '+84 90', b: '-x' },
  ]
  assert.equal(toCsv(rows, AB), `${BOM}A,B\r\n'=1+2,'@SUM(A1)\r\n'+84 90,'-x`)
  // Numbers are left alone, negative ones included.
  assert.equal(toCsv([{ a: -5, b: 2.5 }], AB), `${BOM}A,B\r\n-5,2.5`)
})

test('file names carry the report and its period', () => {
  assert.equal(csvFileName('circulation', '2026-11'), 'circulation-2026-11.csv')
  assert.equal(
    csvFileName('top-books', '2026-11-01_2026-11-15'),
    'top-books-2026-11-01_2026-11-15.csv',
  )
  assert.equal(csvFileName('overdue'), 'overdue.csv')
})
