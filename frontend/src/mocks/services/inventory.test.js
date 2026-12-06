import test from 'node:test'
import assert from 'node:assert/strict'
import { createSeed } from '../seed.js'
import { availability } from './catalog.js'
import {
  addCopies,
  changeCopyStatus,
  deleteCopy,
  updateCopy,
} from './inventory.js'

const byEmail = (db, email) => db.users.find((u) => u.email === email)
const copyWith = (db, status) => db.copies.find((c) => c.status === status)

test('addCopies adds a batch as AVAILABLE with trimmed, upper-case barcodes', () => {
  const db = createSeed()
  const book = db.books[0]
  const before = availability(db, book.id)
  const added = addCopies(db, book.id, {
    copies: [
      { barcode: ' lib-9001 ', location: 'A-1' },
      { barcode: 'LIB-9002' },
      { barcode: 'LIB-9003', acquiredAt: '2026-11-01' },
    ],
  })
  assert.equal(added.length, 3)
  assert.equal(added[0].barcode, 'LIB-9001')
  assert.ok(added.every((c) => c.status === 'AVAILABLE'))
  assert.equal(added[2].acquiredAt, '2026-11-01')
  assert.equal(added[0].book.id, book.id)
  assert.equal(
    availability(db, book.id).availableCopies,
    before.availableCopies + 3,
  )
})

test('addCopies rejects the whole batch on a bad or duplicate barcode', () => {
  const db = createSeed()
  const book = db.books[0]
  const count = db.copies.length
  assert.throws(
    () => addCopies(db, book.id, { copies: [{ barcode: 'A' }] }),
    (e) => e.status === 400 && e.code === 'validation',
  )
  assert.throws(
    () => addCopies(db, book.id, { copies: [] }),
    (e) => e.status === 400 && e.code === 'validation',
  )
  assert.throws(
    () =>
      addCopies(db, book.id, {
        copies: [{ barcode: 'LIB-1' + '0'.repeat(2) }, { barcode: 'lib-100' }],
      }),
    (e) => e.status === 400 && e.code === 'DUPLICATE_BARCODE',
  )
  const taken = db.copies[0].barcode
  assert.throws(
    () =>
      addCopies(db, book.id, {
        copies: [{ barcode: 'LIB-NEW-1' }, { barcode: taken.toLowerCase() }],
      }),
    (e) =>
      e.status === 409 &&
      e.code === 'BARCODE_EXISTS' &&
      e.params.barcode === taken,
  )
  assert.equal(db.copies.length, count)
  assert.throws(
    () => addCopies(db, 9999, { copies: [{ barcode: 'LIB-X1' }] }),
    (e) => e.status === 404,
  )
})

test('updateCopy changes location and acquiredAt only', () => {
  const db = createSeed()
  const copy = db.copies[0]
  const res = updateCopy(db, copy.id, { location: 'Z-9', status: 'LOST' })
  assert.equal(res.location, 'Z-9')
  assert.equal(res.status, copy.status)
  assert.throws(
    () => updateCopy(db, 99999, { location: 'A' }),
    (e) => e.status === 404 && e.code === 'COPY_NOT_FOUND',
  )
})

test('manual status changes follow F04 BR-3 and are audited', () => {
  const db = createSeed()
  const librarian = byEmail(db, 'librarian@demo.local')
  const copy = copyWith(db, 'AVAILABLE')
  assert.equal(
    changeCopyStatus(db, copy.id, 'DAMAGED', librarian).status,
    'DAMAGED',
  )
  assert.deepEqual(db.auditLogs.at(-1).details, {
    barcode: copy.barcode,
    from: 'AVAILABLE',
    to: 'DAMAGED',
  })
  assert.equal(db.auditLogs.at(-1).action, 'COPY_STATUS_CHANGED')
  assert.equal(
    changeCopyStatus(db, copy.id, 'AVAILABLE', librarian).status,
    'AVAILABLE',
  )
  assert.equal(
    changeCopyStatus(db, copy.id, 'WITHDRAWN', librarian).status,
    'WITHDRAWN',
  )
  // WITHDRAWN is final.
  assert.throws(
    () => changeCopyStatus(db, copy.id, 'AVAILABLE', librarian),
    (e) => e.status === 409 && e.code === 'COPY_STATUS_NOT_ALLOWED',
  )
  const onLoan = copyWith(db, 'ON_LOAN')
  assert.equal(
    changeCopyStatus(db, onLoan.id, 'LOST', librarian).status,
    'LOST',
  )
  const other = copyWith(db, 'AVAILABLE')
  for (const target of ['ON_LOAN', 'ON_HOLD']) {
    assert.throws(
      () => changeCopyStatus(db, other.id, target, librarian),
      (e) =>
        e.status === 409 &&
        e.code === 'COPY_STATUS_NOT_ALLOWED' &&
        e.params.from === 'AVAILABLE' &&
        e.params.to === target,
    )
  }
  assert.throws(
    () => changeCopyStatus(db, other.id, 'BROKEN', librarian),
    (e) => e.status === 400 && e.code === 'validation',
  )
})

test('a copy can be deleted only if it was never lent', () => {
  const db = createSeed()
  const lent = db.copies.find((c) => db.loans.some((l) => l.copyId === c.id))
  assert.throws(
    () => deleteCopy(db, lent.id),
    (e) => e.status === 409 && e.code === 'COPY_HAS_LOANS',
  )
  const [fresh] = addCopies(db, db.books[0].id, {
    copies: [{ barcode: 'LIB-DEL-1' }],
  })
  deleteCopy(db, fresh.id)
  assert.ok(!db.copies.some((c) => c.id === fresh.id))
})
