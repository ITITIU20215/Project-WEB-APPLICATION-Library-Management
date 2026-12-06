import test from 'node:test'
import assert from 'node:assert/strict'
import { createSeed } from '../seed.js'
import {
  createAuthor,
  createBook,
  createCategory,
  createPublisher,
  deleteAuthor,
  deleteBook,
  deleteCategory,
  deletePublisher,
  isValidIsbn,
  updateBook,
  updateCategory,
  updatePublisher,
} from './catalog.js'

const byEmail = (db, email) => db.users.find((u) => u.email === email)
const fieldOf = (e, field) => e.fieldErrors.some((f) => f.field === field)
const bookBody = (over = {}) => ({
  isbn: '978-0-13-468599-1',
  title: 'The Pragmatic Programmer',
  authorIds: [1],
  categoryIds: [1],
  publisherId: 1,
  publicationYear: 2019,
  language: 'en',
  pages: 352,
  ...over,
})

test('isValidIsbn checks ISBN-10 and ISBN-13 checksums', () => {
  assert.ok(isValidIsbn('9780132350884'))
  assert.ok(isValidIsbn('0132350882'))
  assert.ok(isValidIsbn('080442957X'))
  assert.ok(!isValidIsbn('9780132350885'))
  assert.ok(!isValidIsbn('12345'))
})

test('createBook stores the ISBN without hyphens and returns a BookDetail', () => {
  const db = createSeed()
  const book = createBook(db, bookBody())
  assert.equal(book.isbn, '9780134685991')
  assert.equal(book.totalCopies, 0)
  assert.deepEqual(
    book.authors.map((a) => a.id),
    [1],
  )
  assert.deepEqual(
    book.categories.map((c) => c.id),
    [1],
  )
  assert.equal(book.publisher.id, 1)
  assert.ok(db.books.some((b) => b.id === book.id))
})

test('createBook validates ISBN, title, year, cover and ids', () => {
  const db = createSeed()
  const err = (body) => {
    try {
      createBook(db, body)
    } catch (e) {
      return e
    }
    assert.fail('expected an error')
  }
  const e1 = err(bookBody({ isbn: '9780132350885' }))
  assert.equal(e1.status, 400)
  assert.equal(e1.code, 'validation')
  assert.ok(fieldOf(e1, 'isbn'))
  assert.ok(fieldOf(err(bookBody({ title: '  ' })), 'title'))
  assert.ok(
    fieldOf(err(bookBody({ publicationYear: 1449 })), 'publicationYear'),
  )
  assert.ok(
    fieldOf(err(bookBody({ publicationYear: 2099 })), 'publicationYear'),
  )
  assert.ok(fieldOf(err(bookBody({ coverUrl: 'ftp://x' })), 'coverUrl'))
  assert.ok(fieldOf(err(bookBody({ authorIds: [] })), 'authorIds'))
  assert.ok(fieldOf(err(bookBody({ categoryIds: [999] })), 'categoryIds'))
  assert.ok(fieldOf(err(bookBody({ publisherId: 999 })), 'publisherId'))
})

test('a duplicate ISBN is 409, also when written with hyphens', () => {
  const db = createSeed()
  assert.throws(
    () => createBook(db, bookBody({ isbn: '978-0-13-235088-4' })),
    (e) => e.status === 409 && e.code === 'ISBN_EXISTS',
  )
})

test('updateBook keeps its own ISBN but refuses another book’s', () => {
  const db = createSeed()
  const book = db.books[0]
  const updated = updateBook(
    db,
    book.id,
    bookBody({ isbn: book.isbn, title: 'New title' }),
  )
  assert.equal(updated.title, 'New title')
  assert.throws(
    () => updateBook(db, book.id, bookBody({ isbn: db.books[1].isbn })),
    (e) => e.status === 409 && e.code === 'ISBN_EXISTS',
  )
  assert.throws(
    () => updateBook(db, 9999, bookBody()),
    (e) => e.status === 404 && e.code === 'BOOK_NOT_FOUND',
  )
})

test('deleteBook refuses a book with copies and audits a deletion', () => {
  const db = createSeed()
  const admin = byEmail(db, 'admin@demo.local')
  assert.throws(
    () => deleteBook(db, db.books[0].id, admin),
    (e) => e.status === 409 && e.code === 'BOOK_HAS_COPIES',
  )
  const fresh = createBook(db, bookBody())
  deleteBook(db, fresh.id, admin)
  assert.ok(!db.books.some((b) => b.id === fresh.id))
  const entry = db.auditLogs.at(-1)
  assert.equal(entry.action, 'BOOK_DELETED')
  assert.equal(entry.entityId, fresh.id)
  assert.equal(entry.actorId, admin.id)
})

test('authors: create, and delete only when no book uses them', () => {
  const db = createSeed()
  const author = createAuthor(db, { name: 'Andrew Hunt', bio: null })
  assert.equal(author.name, 'Andrew Hunt')
  // Two authors may share a name.
  assert.equal(createAuthor(db, { name: 'Andrew Hunt' }).name, 'Andrew Hunt')
  assert.throws(
    () => createAuthor(db, { name: '' }),
    (e) => e.status === 400 && fieldOf(e, 'name'),
  )
  assert.throws(
    () => deleteAuthor(db, 1),
    (e) => e.status === 409 && e.code === 'AUTHOR_IN_USE',
  )
  deleteAuthor(db, author.id)
  assert.ok(!db.authors.some((a) => a.id === author.id))
  assert.throws(
    () => deleteAuthor(db, 9999),
    (e) => e.status === 404 && e.code === 'AUTHOR_NOT_FOUND',
  )
})

test('category and publisher names are unique, ignoring case', () => {
  const db = createSeed()
  const existing = db.categories[0].name
  assert.throws(
    () => createCategory(db, { name: existing.toUpperCase() }),
    (e) => e.status === 409 && e.code === 'CATEGORY_EXISTS',
  )
  const cat = createCategory(db, {
    name: 'Triết học',
    description: 'Sách triết',
  })
  // PUT replaces the category: a blank description clears it.
  assert.deepEqual(updateCategory(db, cat.id, { name: 'Triết học' }), {
    id: cat.id,
    name: 'Triết học',
    description: null,
  })
  assert.throws(
    () => updateCategory(db, cat.id, { name: existing }),
    (e) => e.status === 409 && e.code === 'CATEGORY_EXISTS',
  )
  assert.throws(
    () => deleteCategory(db, db.categories[0].id),
    (e) => e.status === 409 && e.code === 'CATEGORY_IN_USE',
  )
  deleteCategory(db, cat.id)

  const pub = createPublisher(db, { name: 'NXB Mới' })
  assert.throws(
    () => createPublisher(db, { name: 'nxb mới' }),
    (e) => e.status === 409 && e.code === 'PUBLISHER_EXISTS',
  )
  assert.equal(
    updatePublisher(db, pub.id, { name: 'NXB Mới 2' }).name,
    'NXB Mới 2',
  )
  assert.throws(
    () => deletePublisher(db, db.books[0].publisherId),
    (e) => e.status === 409 && e.code === 'PUBLISHER_IN_USE',
  )
  deletePublisher(db, pub.id)
  assert.throws(
    () => deletePublisher(db, pub.id),
    (e) => e.status === 404 && e.code === 'PUBLISHER_NOT_FOUND',
  )
})
