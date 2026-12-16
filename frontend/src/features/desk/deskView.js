// Pure helpers for the desk pages (F06, F08): what the librarian must notice.

// Warnings in the order the checkout checks them (F06 BR, E2E-04 step 4).
export function memberDeskStatus({ member, activeLoans, fines, maxLoans }) {
  const loans = activeLoans ?? []
  const activeCount = loans.length
  const overdueCount = loans.filter((l) => l.overdue).length
  const warnings = []
  if (member?.status && member.status !== 'ACTIVE') warnings.push('inactive')
  if (fines?.blocked) warnings.push('blocked')
  if (maxLoans != null && activeCount >= maxLoans) warnings.push('limit')
  if (overdueCount > 0) warnings.push('overdue')
  return {
    activeCount,
    maxLoans: maxLoans ?? null,
    overdueCount,
    outstanding: fines?.outstandingBalance ?? 0,
    threshold: fines?.blockThreshold ?? null,
    warnings,
  }
}

// ON_HOLD is allowed: the server checks that the hold is this member's.
export const canCheckOutCopy = (copy) =>
  copy?.status === 'AVAILABLE' || copy?.status === 'ON_HOLD'

// What the return result card shows. A fine wins the tone over a hold.
export function returnOutcome({ fine, reservation }) {
  const heldFor = reservation?.member?.fullName ?? null
  return {
    tone: fine ? 'danger' : heldFor ? 'info' : 'success',
    onTime: !fine,
    fine: fine ?? null,
    heldFor,
  }
}
