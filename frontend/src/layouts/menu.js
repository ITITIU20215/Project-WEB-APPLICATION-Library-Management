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
    item('/search', 'item.books', 'BookOutlined'),
    item('/staff/catalog/authors', 'item.catalog', 'TagsOutlined'),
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

// Longest menu path that prefixes the pathname (segment-aware).
export function selectedPath(groups, pathname) {
  let best = null
  for (const g of groups)
    for (const i of g.items)
      if (
        (pathname === i.path || pathname.startsWith(`${i.path}/`)) &&
        (!best || i.path.length > best.length)
      )
        best = i.path
  return best
}
