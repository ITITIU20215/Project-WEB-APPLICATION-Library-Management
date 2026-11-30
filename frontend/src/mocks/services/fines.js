import { MockError } from '../errors.js'
import { daysBetween, nowIso } from '../clock.js'
import { audit, nextIdIn } from './audit.js'
import { getSetting } from './settings.js'

const METHODS = ['CASH', 'TRANSFER']

const validation = (field, message) =>
  new MockError(400, 'Validation failed', {
    code: 'validation',
    fieldErrors: [{ field, message }],
  })

export const requireFine = (db, id) => {
  const fine = db.fines.find((f) => f.id === Number(id))
  if (!fine) {
    throw new MockError(404, 'Fine not found', {
      code: 'FINE_NOT_FOUND',
      params: { id },
    })
  }
  return fine
}

export const paidAmount = (db, fine) =>
  db.payments
    .filter((p) => p.fineId === fine.id)
    .reduce((sum, p) => sum + p.amount, 0)

const owed = (db, fine) => fine.amount - paidAmount(db, fine)

// F08 BR-7: only UNPAID fines count.
export const outstanding = (db, memberId) =>
  db.fines
    .filter((f) => f.memberId === memberId && f.status === 'UNPAID')
    .reduce((sum, f) => sum + owed(db, f), 0)

export const isBlocked = (db, memberId) =>
  outstanding(db, memberId) >= getSetting(db, 'fine.block.threshold')

// F08 BR-1/BR-2: one fine per loan, none when returned on time.
export function createOverdueFine(db, loan) {
  const existing = db.fines.find((f) => f.loanId === loan.id)
  if (existing) return existing
  const daysOverdue = daysBetween(
    loan.dueDate,
    (loan.returnedAt ?? nowIso()).slice(0, 10),
  )
  if (daysOverdue <= 0) return null
  const at = nowIso()
  const fine = {
    id: nextIdIn(db.fines),
    loanId: loan.id,
    memberId: loan.memberId,
    daysOverdue,
    amount: daysOverdue * getSetting(db, 'fine.per.day'),
    status: 'UNPAID',
    waivedBy: null,
    waiveReason: null,
    createdAt: at,
    updatedAt: at,
  }
  db.fines.push(fine)
  return fine
}

export function recordPayment(db, { fineId, amount, method, staffId }) {
  const fine = requireFine(db, fineId)
  const value = Number(amount)
  if (typeof amount === 'boolean' || !Number.isFinite(value) || value <= 0)
    throw validation('amount', 'must be greater than 0')
  if (!METHODS.includes(method))
    throw validation('method', `must be one of ${METHODS.join(', ')}`)
  if (fine.status !== 'UNPAID') {
    throw new MockError(409, 'Fine is not unpaid', { code: 'FINE_NOT_UNPAID' })
  }
  const balance = owed(db, fine)
  if (value > balance) {
    throw new MockError(
      400,
      `Payment exceeds the outstanding amount (${balance})`,
      {
        code: 'PAYMENT_EXCEEDS_BALANCE',
        params: { outstanding: balance },
      },
    )
  }
  const payment = {
    id: nextIdIn(db.payments),
    fineId: fine.id,
    amount: value,
    method,
    receivedBy: staffId,
    createdAt: nowIso(),
  }
  db.payments.push(payment)
  if (value === balance) {
    fine.status = 'PAID'
    fine.updatedAt = nowIso()
  }
  audit(db, {
    actorId: staffId,
    action: 'FINE_PAYMENT',
    entityType: 'FINE',
    entityId: fine.id,
    details: { amount: value, method },
  })
  return { payment, fine }
}

export function waiveFine(db, { fineId, reason, adminId }) {
  const fine = requireFine(db, fineId)
  const text = String(reason ?? '').trim()
  if (!text) throw validation('reason', 'must not be blank')
  if (fine.status !== 'UNPAID') {
    throw new MockError(409, 'Fine is not unpaid', { code: 'FINE_NOT_UNPAID' })
  }
  fine.status = 'WAIVED'
  fine.waivedBy = adminId
  fine.waiveReason = text
  fine.updatedAt = nowIso()
  audit(db, {
    actorId: adminId,
    action: 'FINE_WAIVED',
    entityType: 'FINE',
    entityId: fine.id,
    details: { reason: text },
  })
  return fine
}

export const toFineSummary = (fine) => ({
  id: fine.id,
  amount: fine.amount,
  status: fine.status,
})

export const toPaymentResponse = (payment) => ({ ...payment })

export function toFineResponse(db, fine, { withPayments = false } = {}) {
  const loan = db.loans.find((l) => l.id === fine.loanId)
  const copy = db.copies.find((c) => c.id === loan.copyId)
  const book = db.books.find((b) => b.id === copy.bookId)
  const member = db.users.find((u) => u.id === fine.memberId)
  const paid = paidAmount(db, fine)
  const out = {
    id: fine.id,
    status: fine.status,
    amount: fine.amount,
    paid,
    outstanding: fine.status === 'UNPAID' ? fine.amount - paid : 0,
    daysOverdue: fine.daysOverdue,
    waiveReason: fine.waiveReason,
    createdAt: fine.createdAt,
    loan: { id: loan.id, dueDate: loan.dueDate, returnedAt: loan.returnedAt },
    book: { id: book.id, title: book.title },
    member: { id: member.id, fullName: member.fullName },
  }
  if (withPayments) {
    out.payments = db.payments
      .filter((p) => p.fineId === fine.id)
      .map(toPaymentResponse)
  }
  return out
}

export const memberFineSummary = (db, memberId) => ({
  outstandingBalance: outstanding(db, memberId),
  blocked: isBlocked(db, memberId),
  threshold: getSetting(db, 'fine.block.threshold'),
})
