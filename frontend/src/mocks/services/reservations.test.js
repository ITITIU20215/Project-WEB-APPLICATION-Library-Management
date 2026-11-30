import test from 'node:test'
import assert from 'node:assert/strict'
import { createSeed } from '../seed.js'
import {
  cancelHold,
  hasPendingReservations,
  placeHold,
  queuePosition,
} from './reservations.js'
import { returnCopy } from './circulation.js'

const setup = () => {
  const db = createSeed()
  const user = (email) => db.users.find((u) => u.email === email)
  const book = (title) => db.books.find((b) => b.title === title)
  return { db, user, book }
}
const ALGO = 'Introduction to Algorithms (4th ed.)'

test('placeHold on a book with an AVAILABLE copy is refused (F07 BR-1)', () => {
  const { db, user, book } = setup()
  assert.throws(
    () =>
      placeHold(db, {
        bookId: book('Design Patterns').id,
        memberId: user('member20@demo.local').id,
      }),
    (err) => err.status === 409 && err.code === 'HOLD_COPY_AVAILABLE',
  )
})

test('placeHold on a fully lent book queues the member as PENDING', () => {
  const { db, user, book } = setup()
  const who = user('member20@demo.local')
  const hold = placeHold(db, { bookId: book(ALGO).id, memberId: who.id })
  assert.equal(hold.status, 'PENDING')
  assert.equal(queuePosition(db, hold), 3)
  assert.equal(hasPendingReservations(db, book('Clean Code').id), true)
  assert.equal(hasPendingReservations(db, book('Design Patterns').id), false)
  assert.throws(
    () => placeHold(db, { bookId: book(ALGO).id, memberId: who.id }),
    (err) => err.status === 409 && err.code === 'HOLD_EXISTS',
  )
})

test('placeHold refuses a book on loan to the member and blocked members', () => {
  const { db, user, book } = setup()
  assert.throws(
    () =>
      placeHold(db, {
        bookId: book('Clean Code').id,
        memberId: user('member@demo.local').id,
      }),
    (err) => err.code === 'HOLD_ON_LOAN',
  )
  assert.throws(
    () =>
      placeHold(db, {
        bookId: book(ALGO).id,
        memberId: user('blocked@demo.local').id,
      }),
    (err) => err.status === 403 && err.code === 'FINES_OVER_LIMIT',
  )
})

test('cancelling an open hold sets CANCELLED; a closed hold cannot be cancelled', () => {
  const { db, user, book } = setup()
  const member = user('member@demo.local')
  const hold = db.reservations.find(
    (r) => r.memberId === member.id && r.bookId === book(ALGO).id,
  )
  cancelHold(db, { id: hold.id, user: member })
  assert.equal(hold.status, 'CANCELLED')
  assert.throws(
    () => cancelHold(db, { id: hold.id, user: member }),
    (err) => err.status === 409 && err.code === 'HOLD_NOT_OPEN',
  )
})

test('a member cannot cancel the hold of someone else', () => {
  const { db, user, book } = setup()
  const hold = db.reservations.find((r) => r.bookId === book(ALGO).id)
  assert.throws(
    () => cancelHold(db, { id: hold.id, user: user('blocked@demo.local') }),
    (err) => err.status === 403 && err.code === 'NOT_OWNER',
  )
})

test('cancelling a READY hold passes the copy to the next hold', () => {
  const { db, user, book } = setup()
  const staff = user('librarian@demo.local')
  const { reservation } = returnCopy(db, {
    barcode: 'IU-000402',
    staffId: staff.id,
  })
  cancelHold(db, { id: reservation.id, user: user('member@demo.local') })
  const next = db.reservations.find(
    (r) => r.bookId === book(ALGO).id && r.status === 'READY',
  )
  assert.notEqual(next.memberId, reservation.memberId)
  assert.equal(next.copyId, reservation.copyId)
})

test('queuePosition counts only earlier PENDING holds', () => {
  const { db, book } = setup()
  const pending = db.reservations
    .filter((r) => r.bookId === book(ALGO).id)
    .sort((a, b) => a.createdAt.localeCompare(b.createdAt))
  assert.equal(queuePosition(db, pending[0]), 1)
  assert.equal(queuePosition(db, pending[1]), 2)
  pending[0].status = 'CANCELLED'
  assert.equal(queuePosition(db, pending[1]), 1)
})
