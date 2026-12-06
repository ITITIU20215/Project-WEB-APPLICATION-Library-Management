const item = (path, labelKey, icon, badge) =>
  badge ? { path, labelKey, icon, badge } : { path, labelKey, icon }
const group = (key, items) => ({ key, labelKey: `group.${key}`, items })

const find = (extra = []) =>
  group('find', [item('/search', 'item.search', 'SearchOutlined'), ...extra])

const staffGroups = (adminReports) => [
  group('overview', [item('/staff', 'item.dashboard', 'DashboardOutlined')]),
  group('desk', [
    item('/desk/checkout', 'item.checkout', 'SendOutlined'),
    item('/desk/return', 'item.return', 'RollbackOutlined'),
    item('/staff/copies/lookup', 'item.copyLookup', 'BarcodeOutlined'),
    item('/staff/reservations', 'item.holdShelf', 'InboxOutlined'),
  ]),
  group('manage', [
    item('/staff/loans', 'item.loans', 'SwapOutlined'),
    {
      ...item('/search', 'item.books', 'BookOutlined'),
      also: ['/books', '/staff/books'],
    },
    {
      ...item('/staff/catalog/authors', 'item.catalog', 'TagsOutlined'),
      also: ['/staff/catalog'],
    },
    item('/staff/users', 'item.users', 'TeamOutlined'),
    item('/staff/fines', 'item.fines', 'DollarOutlined'),
  ]),
  group('reports', [
    item('/staff/reports/overdue', 'item.reportOverdue', 'ClockCircleOutlined'),
    ...(adminReports
      ? [
          item(
            '/staff/reports/circulation',
            'item.reportCirculation',
            'LineChartOutlined',
          ),
          item(
            '/staff/reports/top-books',
            'item.reportTopBooks',
            'TrophyOutlined',
          ),
          item(
            '/staff/reports/active-members',
            'item.reportActiveMembers',
            'UserSwitchOutlined',
          ),
        ]
      : []),
  ]),
]

export function menuFor(role) {
  switch (role) {
    case 'MEMBER':
      return [
        find(),
        group('mine', [
          item('/my/loans', 'item.myLoans', 'ReadOutlined', 'overdueLoans'),
          item(
            '/my/reservations',
            'item.myReservations',
            'BellOutlined',
            'readyHolds',
          ),
          item('/my/fines', 'item.myFines', 'DollarOutlined'),
          item('/my/wishlist', 'item.wishlist', 'HeartOutlined'),
        ]),
      ]
    case 'LIBRARIAN':
      return staffGroups(false)
    case 'ADMIN':
      return [
        ...staffGroups(true),
        group('system', [
          item('/staff/users/new', 'item.createStaff', 'UserAddOutlined'),
          item('/staff/settings', 'item.settings', 'SettingOutlined'),
          item('/staff/audit', 'item.auditLog', 'AuditOutlined'),
        ]),
      ]
    default:
      return [find([item('/rules', 'item.rules', 'FileTextOutlined')])]
  }
}

// Menu path whose own path or `also` prefix is the longest one that prefixes
// the pathname (segment-aware).
export function selectedPath(groups, pathname) {
  let best = null
  let bestLength = -1
  for (const g of groups)
    for (const i of g.items)
      for (const prefix of [i.path, ...(i.also ?? [])])
        if (
          (pathname === prefix || pathname.startsWith(`${prefix}/`)) &&
          prefix.length > bestLength
        ) {
          best = i.path
          bestLength = prefix.length
        }
  return best
}
