import test from 'node:test'
import assert from 'node:assert/strict'
import { createSeed } from '../seed.js'
import { toBookDetail, toBookSummary } from './catalog.js'

const bookByTitle = (db, title) => db.books.find((b) => b.title === title)

test('BookSummary carries the shelf of an available copy', () => {
  const db = createSeed()
  const book = bookByTitle(db, 'Giáo trình Vật lý đại cương A1')
  assert.equal(toBookSummary(db, book).shelfLocation, 'B2-14')
})

test('shelfLocation falls back to a held copy, and is null with no copies', () => {
  const db = createSeed()
  const book = db.books[0]
  for (const c of db.copies.filter((x) => x.bookId === book.id))
    c.status = 'ON_LOAN'
  const first = db.copies.find((c) => c.bookId === book.id)
  assert.equal(toBookSummary(db, book).shelfLocation, first.location)
  db.copies = db.copies.filter((c) => c.bookId !== book.id)
  assert.equal(toBookSummary(db, book).shelfLocation, null)
})

test('waitingCount counts only PENDING holds of the book', () => {
  const db = createSeed()
  const book = db.books[0]
  const base = toBookSummary(db, book).waitingCount
  const hold = (status) => ({
    id: 9000 + db.reservations.length,
    bookId: book.id,
    memberId: 1,
    status,
    createdAt: '2026-11-29T00:00:00.000Z',
  })
  db.reservations.push(hold('PENDING'), hold('READY'), hold('CANCELLED'))
  assert.equal(toBookSummary(db, book).waitingCount, base + 1)
  assert.equal(toBookDetail(db, book).waitingCount, base + 1)
  assert.equal(typeof toBookDetail(db, book).shelfLocation, 'string')
})
