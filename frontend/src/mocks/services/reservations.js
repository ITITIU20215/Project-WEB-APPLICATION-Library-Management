import { MockError } from '../errors.js'
import { addDays, nowIso, today } from '../clock.js'
import { paginate } from '../paging.js'
import { availability, requireBook } from './catalog.js'
import { nextIdIn } from './audit.js'
import { isBlocked, outstanding } from './fines.js'
import { notify } from './notifications.js'
import { getSetting } from './settings.js'

const OPEN = ['PENDING', 'READY']
const MAX_OPEN_HOLDS = 5

export const isOpen = (r) => OPEN.includes(r.status)

const conflict = (message, code, params) =>
  new MockError(409, message, { code, params })

export function requireReservation(db, id) {
  const r = db.reservations.find((x) => x.id === Number(id))
  if (!r) {
    throw new MockError(404, 'Reservation not found', {
      code: 'HOLD_NOT_FOUND',
      params: { id },
    })
  }
  return r
}

// F07 BR-4: FIFO by createdAt, ties broken by id.
const before = (a, b) => a.createdAt.localeCompare(b.createdAt) || a.id - b.id

export const hasPendingReservations = (db, bookId) =>
  db.reservations.some((r) => r.bookId === bookId && r.status === 'PENDING')

// 1-based position among PENDING holds of the same book.
export const queuePosition = (db, reservation) =>
  db.reservations.filter(
    (r) =>
      r.bookId === reservation.bookId &&
      r.status === 'PENDING' &&
      r.id !== reservation.id &&
      before(r, reservation) < 0,
  ).length + 1

export function placeHold(db, { bookId, memberId }) {
  const book = requireBook(db, bookId)
  if (isBlocked(db, memberId)) {
    const limit = getSetting(db, 'fine.block.threshold')
    const owing = outstanding(db, memberId)
    throw new MockError(
      403,
      `Unpaid fines (${owing}) exceed the limit (${limit})`,
      {
        code: 'FINES_OVER_LIMIT',
        params: { outstanding: owing, limit },
      },
    )
  }
  const { availableCopies } = availability(db, book.id)
  if (availableCopies > 0) {
    throw conflict(
      'This book has an available copy; a hold is not needed',
      'HOLD_COPY_AVAILABLE',
    )
  }
  const holdable = db.copies.some(
    (c) =>
      c.bookId === book.id && c.status !== 'WITHDRAWN' && c.status !== 'LOST',
  )
  if (!holdable) {
    throw conflict('This book has no copies to hold', 'HOLD_NO_COPIES')
  }
  const mine = db.reservations.filter(
    (r) => r.memberId === memberId && isOpen(r),
  )
  if (mine.some((r) => r.bookId === book.id)) {
    throw conflict('You already have a hold on this book', 'HOLD_EXISTS')
  }
  const copyIds = new Set(
    db.copies.filter((c) => c.bookId === book.id).map((c) => c.id),
  )
  const onLoan = db.loans.some(
    (l) =>
      l.memberId === memberId && l.status === 'ACTIVE' && copyIds.has(l.copyId),
  )
  if (onLoan) {
    throw conflict('You already have this book on loan', 'HOLD_ON_LOAN')
  }
  if (mine.length >= MAX_OPEN_HOLDS) {
    throw conflict(
      `Hold limit reached (${MAX_OPEN_HOLDS})`,
      'HOLD_LIMIT_REACHED',
      { limit: MAX_OPEN_HOLDS },
    )
  }
  const at = nowIso()
  const reservation = {
    id: nextIdIn(db.reservations),
    bookId: book.id,
    memberId,
    copyId: null,
    status: 'PENDING',
    readyAt: null,
    expiresAt: null,
    createdAt: at,
    updatedAt: at,
  }
  db.reservations.push(reservation)
  return reservation
}

// F07 BR-5: give a returned copy to the oldest PENDING hold, if any.
// The caller marks the copy AVAILABLE when this returns null.
export function fulfilOnReturn(db, copy) {
  const next = db.reservations
    .filter((r) => r.bookId === copy.bookId && r.status === 'PENDING')
    .sort(before)[0]
  if (!next) return null
  next.status = 'READY'
  next.copyId = copy.id
  next.readyAt = nowIso()
  next.expiresAt = addDays(today(), getSetting(db, 'hold.pickup.days'))
  next.updatedAt = nowIso()
  copy.status = 'ON_HOLD'
  const book = db.books.find((b) => b.id === copy.bookId)
  notify(db, {
    userId: next.memberId,
    type: 'HOLD_READY',
    params: {
      reservationId: next.id,
      bookTitle: book.title,
      barcode: copy.barcode,
      expiresAt: next.expiresAt,
    },
  })
  return next
}

export function cancelHold(db, { id, user }) {
  const r = requireReservation(db, id)
  if (user.role === 'MEMBER' && r.memberId !== user.id) {
    throw new MockError(403, 'Not your hold', { code: 'NOT_OWNER' })
  }
  if (!isOpen(r)) {
    throw conflict('This hold can no longer be cancelled', 'HOLD_NOT_OPEN')
  }
  const wasReady = r.status === 'READY'
  r.status = 'CANCELLED'
  r.updatedAt = nowIso()
  if (wasReady) {
    const copy = db.copies.find((c) => c.id === r.copyId)
    if (copy && !fulfilOnReturn(db, copy)) copy.status = 'AVAILABLE'
  }
  return r
}

export function toReservationResponse(db, r) {
  const book = db.books.find((b) => b.id === r.bookId)
  const member = db.users.find((u) => u.id === r.memberId)
  const copy = r.copyId ? db.copies.find((c) => c.id === r.copyId) : null
  return {
    id: r.id,
    status: r.status,
    queuePosition: r.status === 'PENDING' ? queuePosition(db, r) : null,
    createdAt: r.createdAt,
    readyAt: r.readyAt,
    expiresAt: r.expiresAt,
    book: { id: book.id, title: book.title },
    member: { id: member.id, fullName: member.fullName },
    copy: copy ? { id: copy.id, barcode: copy.barcode } : null,
  }
}

// F07 GET /reservations and GET /me/reservations.
export function listReservations(db, searchParams, { memberId } = {}) {
  const bookId = searchParams.get('bookId')
  const wanted = searchParams.get('memberId')
  const status = searchParams.get('status')
  const statuses = status ? status.split(',') : null
  const rows = db.reservations
    .filter(
      (r) =>
        (memberId == null || r.memberId === memberId) &&
        (!bookId || r.bookId === Number(bookId)) &&
        (!wanted || r.memberId === Number(wanted)) &&
        (!statuses || statuses.includes(r.status)),
    )
    .sort((a, b) => before(b, a))
    .map((r) => toReservationResponse(db, r))
  return rows
}

export const pageOf = (rows, searchParams) => {
  const noSort = new URLSearchParams(searchParams)
  noSort.delete('sort')
  return paginate(rows, noSort)
}
