// Pure helpers for the member pages and the sidebar badges.

const OPEN = ['PENDING', 'READY']
const WARN_FROM = 70

// Sidebar badges: overdue loans in a page of ACTIVE loans, and READY holds.
// (F06 GET /me/loans has no `overdue` filter, so the page is counted here.)
export function menuBadges(activePage, holds) {
  return {
    overdueLoans: (activePage?.content ?? []).filter((l) => l.overdue).length,
    readyHolds: (holds ?? []).filter((h) => h.status === 'READY').length,
  }
}

// Open holds: READY first (they need action), then the queue order.
// Past holds: newest first.
export function splitHolds(holds) {
  const open = []
  const past = []
  for (const h of holds ?? []) (OPEN.includes(h.status) ? open : past).push(h)
  open.sort(
    (a, b) =>
      (a.status === 'READY' ? 0 : 1) - (b.status === 'READY' ? 0 : 1) ||
      (a.queuePosition ?? 0) - (b.queuePosition ?? 0) ||
      a.createdAt.localeCompare(b.createdAt),
  )
  past.sort((a, b) => b.createdAt.localeCompare(a.createdAt))
  return { open, past }
}

// Unpaid fines against the block threshold (F08 BR-6): amber from 70 %.
export function fineLevel(outstanding, threshold) {
  if (!(threshold > 0)) return { percent: 0, warn: false, blocked: false }
  const percent = Math.min(100, Math.round((outstanding / threshold) * 100))
  return {
    percent,
    warn: percent >= WARN_FROM,
    blocked: outstanding >= threshold,
  }
}

// Why an ACTIVE loan cannot be renewed, for the line under the disabled
// button. LoanResponse only says `canRenew: false`, so the reason is inferred
// in the order of F06 BR checks; what is left is a pending hold (F07).
export function renewBlockReason(loan, { maxRenewals, blocked }) {
  if (loan.status !== 'ACTIVE' || loan.canRenew) return null
  if (loan.overdue) return 'overdue'
  if (maxRenewals != null && loan.renewCount >= maxRenewals) return 'limit'
  if (blocked) return 'fines'
  return 'reserved'
}

// Settings arrive as strings (F09 SettingResponse).
export function settingValue(settings, key, fallback) {
  const n = Number(settings?.find((s) => s.key === key)?.value)
  return Number.isFinite(n) ? n : fallback
}
