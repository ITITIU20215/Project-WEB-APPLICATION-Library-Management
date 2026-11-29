import { nowIso } from './clock.js'
import { buildCatalog } from './seed/catalog.js'
import { buildCirculation } from './seed/history.js'

function mulberry32(seed) {
  let a = seed
  return () => {
    a |= 0
    a = (a + 0x6d2b79f5) | 0
    let t = Math.imul(a ^ (a >>> 15), 1 | a)
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296
  }
}

// Mock only: plain-text password, stripped by toUserResponse.
const PASSWORD = 'demo1234'

const FAMILY = ['Nguyễn', 'Trần', 'Lê', 'Phạm', 'Hoàng', 'Huỳnh', 'Võ', 'Đặng']
const MIDDLE = ['Văn', 'Thị', 'Minh', 'Quốc', 'Thanh', 'Ngọc', 'Gia', 'Hữu']
const GIVEN = [
  'An',
  'Bình',
  'Chi',
  'Dũng',
  'Hà',
  'Khoa',
  'Linh',
  'Phúc',
  'Quân',
  'Trang',
]

const DEMO_USERS = [
  ['member@demo.local', 'Trần Minh Anh', 'MEMBER'],
  ['librarian@demo.local', 'Phạm Quốc Bảo', 'LIBRARIAN'],
  ['admin@demo.local', 'Quản trị viên', 'ADMIN'],
  ['blocked@demo.local', 'Lê Hoàng Nam', 'MEMBER'],
]

const SETTINGS = [
  ['loan.period.days', 14, 'INT', 1, 90, 'Loan period (days)'],
  ['loan.max.active', 5, 'INT', 1, 50, 'Maximum active loans per member'],
  ['loan.max.renewals', 2, 'INT', 0, 10, 'Maximum renewals per loan'],
  ['fine.per.day', 5000, 'DECIMAL', 0, 1000000, 'Fine per overdue day (VND)'],
  [
    'fine.block.threshold',
    50000,
    'DECIMAL',
    0,
    10000000,
    'Unpaid fine total that blocks borrowing (VND)',
  ],
  ['hold.pickup.days', 3, 'INT', 1, 14, 'Days to pick up a ready hold'],
]

export function createSeed() {
  const rand = mulberry32(42)
  const pick = (list) => list[Math.floor(rand() * list.length)]
  const createdAt = nowIso()
  const randomName = () => `${pick(FAMILY)} ${pick(MIDDLE)} ${pick(GIVEN)}`

  const users = []
  const add = (email, fullName, role) =>
    users.push({
      id: users.length + 1,
      email,
      fullName,
      phone: null,
      role,
      status: 'ACTIVE',
      mustChangePassword: false,
      createdAt,
      password: PASSWORD,
    })

  DEMO_USERS.forEach(([email, name, role]) => add(email, name, role))
  add('librarian2@demo.local', randomName(), 'LIBRARIAN')
  // 25 members in total: member + blocked + 23 generated.
  for (let i = 1; i <= 23; i++) {
    add(
      `member${String(i).padStart(2, '0')}@demo.local`,
      randomName(),
      'MEMBER',
    )
  }

  const catalog = buildCatalog(rand, createdAt)
  const circulation = buildCirculation({
    rand,
    users,
    books: catalog.books,
    copies: catalog.copies,
  })

  return {
    users,
    settings: SETTINGS.map(([key, value, type, min, max, description]) => ({
      key,
      value,
      type,
      min,
      max,
      description,
      updatedAt: createdAt,
      updatedBy: null,
    })),
    ...catalog,
    ...circulation,
    fines: circulation.fines,
    payments: [],
    notifications: [],
    auditLogs: [],
  }
}
