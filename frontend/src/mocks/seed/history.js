import { addDays, daysBetween } from '../clock.js'

const FINE_PER_DAY = 5000
const COMMENTS = [
  'Nội dung rõ ràng, dễ theo dõi.',
  'Sách hay, rất hữu ích cho môn học.',
  'Clear explanations and good exercises.',
  'A bit dense, but worth the effort.',
  'Ví dụ phong phú, nên đọc trước khi vào học kỳ.',
  'Great reference to keep on the desk.',
  null,
]
// Named fixture copies the E2E flows and tests rely on; never picked at random.
const FIXTURE_BARCODES = new Set([
  'IU-002931',
  'IU-003388',
  'IU-004512',
  'IU-001207',
  'IU-000402',
])
const HISTORY_FROM = '2026-11-01'
const HISTORY_TO = '2026-11-28'

const pad = (n) => String(n).padStart(2, '0')

// Mutates `copies` (statuses) and returns loans, reservations, fines,
// payments, reviews, wishlist and notifications.
export function buildCirculation({ rand, users, books, copies }) {
  const loans = []
  const reservations = []
  const fines = []
  const reviews = []
  const wishlist = []
  const payments = []
  const notifications = []

  const user = (email) => users.find((u) => u.email === email)
  const book = (title) => books.find((b) => b.title === title)
  const copy = (barcode) => copies.find((c) => c.barcode === barcode)
  const copiesOf = (title) => copies.filter((c) => c.bookId === book(title).id)
  const timeOf = (date) =>
    `${date}T${pad(1 + Math.floor(rand() * 9))}:${pad(Math.floor(rand() * 60))}:00.000Z`

  const member = user('member@demo.local')
  const blocked = user('blocked@demo.local')
  const staff = user('librarian@demo.local')
  const others = users.filter(
    (u) =>
      u.role === 'MEMBER' &&
      u !== member &&
      u !== blocked &&
      u.id !== undefined,
  )
  const other = (n) => others[n % others.length]
  const reserved = new Set() // copies used by fixtures, kept out of the history pool

  function addLoan(c, who, checkoutDate, dueDate, extra = {}) {
    const returnedAt = extra.returnedDate ? timeOf(extra.returnedDate) : null
    const loan = {
      id: loans.length + 1,
      copyId: c.id,
      memberId: who.id,
      issuedBy: staff.id,
      checkoutAt: timeOf(checkoutDate),
      dueDate,
      returnedAt,
      returnedTo: returnedAt ? staff.id : null,
      renewCount: extra.renewCount ?? 0,
      status: returnedAt ? 'RETURNED' : 'ACTIVE',
      createdAt: timeOf(checkoutDate),
      updatedAt: returnedAt ?? timeOf(checkoutDate),
    }
    loans.push(loan)
    reserved.add(c.id)
    if (!returnedAt) c.status = 'ON_LOAN'
    return loan
  }

  const activeLoan = (barcode, who, due, renewCount = 0) =>
    addLoan(copy(barcode), who, addDays(due, -14 * (1 + renewCount)), due, {
      renewCount,
    })

  const addHold = (title, who, createdDate) => {
    const created = timeOf(createdDate)
    reservations.push({
      id: reservations.length + 1,
      bookId: book(title).id,
      memberId: who.id,
      copyId: null,
      status: 'PENDING',
      readyAt: null,
      expiresAt: null,
      createdAt: created,
      updatedAt: created,
    })
  }

  const addFine = (loan, who) => {
    const daysOverdue = daysBetween(loan.dueDate, loan.returnedAt.slice(0, 10))
    fines.push({
      id: fines.length + 1,
      loanId: loan.id,
      memberId: who.id,
      daysOverdue,
      amount: daysOverdue * FINE_PER_DAY,
      status: 'UNPAID',
      waivedBy: null,
      waiveReason: null,
      createdAt: loan.returnedAt,
      updatedAt: loan.returnedAt,
    })
  }

  // Introduction to Algorithms: all 4 copies out, member first in the queue.
  const algo = 'Introduction to Algorithms (4th ed.)'
  const algoCopies = copiesOf(algo)
  activeLoan('IU-000402', other(0), '2026-12-01')
  addLoan(algoCopies[1], other(1), '2026-11-19', '2026-12-03')
  addLoan(algoCopies[2], other(2), '2026-11-13', '2026-11-27')
  addLoan(algoCopies[3], other(3), '2026-11-24', '2026-12-08')
  addHold(algo, member, '2026-11-20')
  addHold(algo, other(5), '2026-11-22')

  // Member's three ACTIVE loans.
  activeLoan('IU-004512', member, '2026-11-29')
  activeLoan('IU-003388', member, '2026-11-22', 2)
  activeLoan('IU-001207', member, '2026-12-06', 1)

  // Clean Code: second copy out, another member waiting.
  addLoan(copiesOf('Clean Code')[1], other(6), '2026-11-18', '2026-12-02')
  addHold('Clean Code', other(7), '2026-11-25')

  // Clean Architecture: every copy out to other members and nobody waiting,
  // so the member can place the first hold on it (E2E-03).
  copiesOf('Clean Architecture')
    .filter((c) => c.status === 'AVAILABLE')
    .forEach((c, i) =>
      addLoan(
        c,
        other(9 + i),
        addDays('2026-11-21', i),
        addDays('2026-12-05', i),
      ),
    )

  // Earlier returned loans that produced the unpaid fines.
  const returnedFined = (title, who, checkout, due, returned) => {
    const loan = addLoan(copiesOf(title)[0], who, checkout, due, {
      returnedDate: returned,
    })
    addFine(loan, who)
    return loan
  }
  const lateLoan = returnedFined(
    'Clean Architecture',
    member,
    '2026-10-20',
    '2026-11-03',
    '2026-11-07',
  )
  returnedFined(
    'Design Patterns',
    blocked,
    '2026-10-11',
    '2026-10-25',
    '2026-10-31',
  )
  returnedFined(
    'Operating System Concepts',
    blocked,
    '2026-10-14',
    '2026-10-28',
    '2026-11-03',
  )

  // A clean returned loan with a review, so the member can show a review.
  addLoan(
    copiesOf('The Pragmatic Programmer')[0],
    member,
    '2026-11-02',
    '2026-11-16',
    {
      returnedDate: '2026-11-12',
    },
  )

  // A fine the member already paid in full, for the payment history.
  const paidLoan = returnedFined(
    'University Physics',
    member,
    '2026-09-15',
    '2026-09-29',
    '2026-10-02',
  )
  const paidFine = fines.at(-1)
  paidFine.status = 'PAID'
  paidFine.updatedAt = paidLoan.returnedAt
  payments.push({
    id: payments.length + 1,
    fineId: paidFine.id,
    amount: paidFine.amount,
    method: 'CASH',
    receivedBy: staff.id,
    createdAt: paidLoan.returnedAt,
  })

  // Member notifications (F11): two unread, one read.
  const activeLoanOf = (barcode) =>
    loans.find((l) => l.copyId === copy(barcode).id && l.status === 'ACTIVE')
  const notifyMember = (type, loan, createdDate, read) => {
    const title = books.find(
      (b) => b.id === copies.find((c) => c.id === loan.copyId).bookId,
    ).title
    notifications.push({
      id: notifications.length + 1,
      userId: member.id,
      type,
      params: { loanId: loan.id, bookTitle: title, dueDate: loan.dueDate },
      loanId: loan.id,
      reservationId: null,
      read,
      createdAt: timeOf(createdDate),
    })
  }
  notifyMember('OVERDUE', lateLoan, '2026-11-04', true)
  notifyMember('OVERDUE', activeLoanOf('IU-003388'), '2026-11-23', false)
  notifyMember('DUE_SOON', activeLoanOf('IU-004512'), '2026-11-27', false)

  // A few more active loans for other members, two of them overdue.
  const pool = () =>
    copies.filter(
      (c) =>
        c.status === 'AVAILABLE' &&
        !reserved.has(c.id) &&
        !FIXTURE_BARCODES.has(c.barcode),
    )
  const extraDue = [
    '2026-11-24',
    '2026-11-26',
    '2026-12-04',
    '2026-12-09',
    '2026-12-10',
    '2026-12-12',
  ]
  extraDue.forEach((due, i) => {
    const candidates = pool()
    addLoan(
      candidates[Math.floor(rand() * candidates.length)],
      other(8 + i),
      addDays(due, -14),
      due,
    )
  })

  // Returned history for the circulation report.
  const busyUntil = new Map()
  const historyLoans = []
  const span = daysBetween(HISTORY_FROM, HISTORY_TO)
  for (let d = 0; d <= span; d++) {
    const day = addDays(HISTORY_FROM, d)
    const target = 3 + Math.floor(rand() * 10)
    for (let n = 0; n < target; n++) {
      const free = pool().filter((c) => (busyUntil.get(c.id) ?? '') < day)
      if (!free.length) break
      const c = free[Math.floor(rand() * free.length)]
      const duration = Math.min(3 + Math.floor(rand() * 11), span - d)
      const returned = addDays(day, duration)
      busyUntil.set(c.id, returned)
      const loan = addLoan(
        c,
        other(Math.floor(rand() * 1000)),
        day,
        addDays(day, 14),
        {
          returnedDate: returned,
        },
      )
      reserved.delete(c.id) // keep it in the pool for later, non-overlapping days
      historyLoans.push(loan)
    }
  }

  // Reviews: members who returned a book.
  const reviewed = new Set()
  const addReview = (loan, rating, comment) => {
    const bookId = copies.find((c) => c.id === loan.copyId).bookId
    const key = `${loan.memberId}:${bookId}`
    if (reviewed.has(key)) return
    reviewed.add(key)
    const at = loan.returnedAt
    reviews.push({
      id: reviews.length + 1,
      bookId,
      memberId: loan.memberId,
      rating,
      comment,
      createdAt: at,
      updatedAt: at,
    })
  }
  const pragmatic = loans.find(
    (l) =>
      l.memberId === member.id &&
      l.copyId === copiesOf('The Pragmatic Programmer')[0].id,
  )
  addReview(pragmatic, 5, 'Rất đáng đọc cho người mới đi làm.')
  historyLoans
    .filter((_, i) => i % 8 === 0)
    .forEach((loan) =>
      addReview(
        loan,
        3 + Math.floor(rand() * 3),
        COMMENTS[Math.floor(rand() * COMMENTS.length)],
      ),
    )

  // Wishlist.
  const wish = (who, title, date) =>
    wishlist.push({
      memberId: who.id,
      bookId: book(title).id,
      createdAt: timeOf(date),
    })
  wish(member, algo, '2026-11-10')
  wish(member, 'Clean Architecture', '2026-11-12')
  wish(member, 'University Physics', '2026-11-15')
  wish(member, 'Introduction to Probability', '2026-11-20')
  wish(other(0), 'Design Patterns', '2026-11-11')
  wish(other(1), 'Campbell Biology', '2026-11-14')

  return {
    loans,
    reservations,
    fines,
    payments,
    reviews,
    wishlist,
    notifications,
  }
}
