import { MockError } from '../errors.js'
import { addDays, daysBetween, nowIso, today } from '../clock.js'
import { audit, nextIdIn } from './audit.js'
import { findCopyByBarcode } from './catalog.js'
import { createOverdueFine, isBlocked, outstanding } from './fines.js'
import { fulfilOnReturn, hasPendingReservations } from './reservations.js'
import { getSetting } from './settings.js'

const conflict = (message, code, params) =>
  new MockError(409, message, { code, params })

export function requireLoan(db, id) {
  const loan = db.loans.find((l) => l.id === Number(id))
  if (!loan) {
    throw new MockError(404, 'Loan not found', {
      code: 'LOAN_NOT_FOUND',
      params: { id },
    })
  }
  return loan
}

const isOverdue = (loan) => loan.status === 'ACTIVE' && loan.dueDate < today()

function requireNotBlocked(db, memberId) {
  if (!isBlocked(db, memberId)) return
  const limit = getSetting(db, 'fine.block.threshold')
  const owing = outstanding(db, memberId)
  throw new MockError(
    403,
    `Unpaid fines (${owing}) exceed the limit (${limit})`,
    { code: 'FINES_OVER_LIMIT', params: { outstanding: owing, limit } },
  )
}

// F06 BR-1..BR-6.
export function checkout(db, { memberId, barcode, staffId }) {
  const member = db.users.find((u) => u.id === Number(memberId))
  if (!member || member.role !== 'MEMBER') {
    throw new MockError(404, 'Member not found', {
      code: 'MEMBER_NOT_FOUND',
      params: { id: memberId },
    })
  }
  if (member.status !== 'ACTIVE') {
    throw conflict('Member account is not active', 'MEMBER_NOT_ACTIVE')
  }
  const copy = findCopyByBarcode(db, barcode)
  requireNotBlocked(db, member.id)

  const limit = getSetting(db, 'loan.max.active')
  const active = db.loans.filter(
    (l) => l.memberId === member.id && l.status === 'ACTIVE',
  ).length
  if (active >= limit) {
    throw conflict(`Loan limit reached (${limit})`, 'LOAN_LIMIT_REACHED', {
      limit,
    })
  }

  const hold =
    copy.status === 'ON_HOLD'
      ? db.reservations.find(
          (r) =>
            r.status === 'READY' &&
            r.copyId === copy.id &&
            r.memberId === member.id,
        )
      : null
  if (copy.status !== 'AVAILABLE' && !hold) {
    throw conflict(
      `Copy ${copy.barcode} is not available (${copy.status})`,
      'COPY_NOT_AVAILABLE',
      { barcode: copy.barcode, status: copy.status },
    )
  }

  const at = nowIso()
  const loan = {
    id: nextIdIn(db.loans),
    copyId: copy.id,
    memberId: member.id,
    issuedBy: staffId,
    checkoutAt: at,
    dueDate: addDays(today(), getSetting(db, 'loan.period.days')),
    returnedAt: null,
    returnedTo: null,
    renewCount: 0,
    status: 'ACTIVE',
    createdAt: at,
    updatedAt: at,
  }
  db.loans.push(loan)
  copy.status = 'ON_LOAN'
  if (hold) {
    hold.status = 'FULFILLED'
    hold.updatedAt = at
  }
  audit(db, {
    actorId: staffId,
    action: 'LOAN_CHECKOUT',
    entityType: 'LOAN',
    entityId: loan.id,
    details: { barcode: copy.barcode, memberId: member.id },
  })
  return loan
}

// F06 BR-7..BR-9.
export function returnCopy(db, { barcode, staffId }) {
  const copy = findCopyByBarcode(db, barcode)
  const loan = db.loans.find(
    (l) => l.copyId === copy.id && l.status === 'ACTIVE',
  )
  if (!loan) {
    throw conflict('No active loan for this copy', 'NO_ACTIVE_LOAN', {
      barcode: copy.barcode,
    })
  }
  const at = nowIso()
  loan.status = 'RETURNED'
  loan.returnedAt = at
  loan.returnedTo = staffId
  loan.updatedAt = at

  const fine = loan.dueDate < today() ? createOverdueFine(db, loan) : null
  const reservation = fulfilOnReturn(db, copy)
  if (!reservation) copy.status = 'AVAILABLE'

  audit(db, {
    actorId: staffId,
    action: 'LOAN_RETURN',
    entityType: 'LOAN',
    entityId: loan.id,
    details: { barcode: copy.barcode, fineId: fine?.id ?? null },
  })
  return { loan, fine, reservation }
}

// F06 BR-10..BR-15. Checks run in the order the doc lists them.
export function renew(db, { loanId, user }) {
  const loan = requireLoan(db, loanId)
  if (user.role === 'MEMBER' && loan.memberId !== user.id) {
    throw new MockError(403, 'Not your loan', { code: 'NOT_OWNER' })
  }
  if (loan.status !== 'ACTIVE') {
    throw conflict('This loan is already returned', 'LOAN_NOT_ACTIVE')
  }
  if (isOverdue(loan)) {
    throw conflict('Overdue loans cannot be renewed', 'LOAN_OVERDUE')
  }
  const limit = getSetting(db, 'loan.max.renewals')
  if (loan.renewCount >= limit) {
    throw conflict(
      `Renewal limit reached (${limit})`,
      'RENEWAL_LIMIT_REACHED',
      {
        limit,
      },
    )
  }
  const copy = db.copies.find((c) => c.id === loan.copyId)
  if (hasPendingReservations(db, copy.bookId)) {
    throw conflict(
      'This book is reserved by another member and cannot be renewed',
      'BOOK_RESERVED',
    )
  }
  requireNotBlocked(db, loan.memberId)

  loan.dueDate = addDays(today(), getSetting(db, 'loan.period.days'))
  loan.renewCount += 1
  loan.updatedAt = nowIso()
  audit(db, {
    actorId: user.id,
    action: 'LOAN_RENEW',
    entityType: 'LOAN',
    entityId: loan.id,
    details: { dueDate: loan.dueDate, renewCount: loan.renewCount },
  })
  return loan
}

function canRenew(db, loan, copy) {
  return (
    loan.status === 'ACTIVE' &&
    !isOverdue(loan) &&
    loan.renewCount < getSetting(db, 'loan.max.renewals') &&
    !hasPendingReservations(db, copy.bookId) &&
    !isBlocked(db, loan.memberId)
  )
}

export function toLoanResponse(db, loan) {
  const copy = db.copies.find((c) => c.id === loan.copyId)
  const book = db.books.find((b) => b.id === copy.bookId)
  const member = db.users.find((u) => u.id === loan.memberId)
  const overdue = isOverdue(loan)
  return {
    id: loan.id,
    status: loan.status,
    checkoutAt: loan.checkoutAt,
    dueDate: loan.dueDate,
    returnedAt: loan.returnedAt,
    renewCount: loan.renewCount,
    overdue,
    daysOverdue: overdue ? daysBetween(loan.dueDate, today()) : 0,
    canRenew: canRenew(db, loan, copy),
    copy: { id: copy.id, barcode: copy.barcode },
    book: { id: book.id, title: book.title },
    member: { id: member.id, fullName: member.fullName, email: member.email },
  }
}

// F06 GET /loans and GET /me/loans filters.
export function listLoans(db, searchParams, { memberId } = {}) {
  const status = searchParams.get('status')
  const wanted = searchParams.get('memberId')
  const overdueOnly = searchParams.get('overdue') === 'true'
  return db.loans
    .filter(
      (l) =>
        (memberId == null || l.memberId === memberId) &&
        (!wanted || l.memberId === Number(wanted)) &&
        (!status || l.status === status) &&
        (!overdueOnly || isOverdue(l)),
    )
    .map((l) => toLoanResponse(db, l))
}
