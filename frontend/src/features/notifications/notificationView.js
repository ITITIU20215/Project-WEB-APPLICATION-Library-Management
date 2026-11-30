// Pure: how a notification reads and where it leads. The server sends only
// `type` + `params` (F11), so the text is built here in the UI language.

const LINKS = {
  DUE_SOON: '/my/loans',
  OVERDUE: '/my/loans',
  HOLD_READY: '/my/reservations',
}

export const notificationLink = (n) => LINKS[n?.type] ?? null

// formatDate(value) is injected so this stays free of i18n and React.
export function notificationMessage(n, formatDate) {
  const params = n?.params ?? {}
  const date = params.expiresAt ?? params.dueDate
  const known = n?.type in LINKS
  return {
    key: `notifications:type.${known ? n.type : 'other'}`,
    params: {
      title: params.bookTitle ?? '',
      date: date ? formatDate(date) : '',
    },
  }
}
