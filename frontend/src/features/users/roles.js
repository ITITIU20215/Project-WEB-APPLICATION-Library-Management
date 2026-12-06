// F02 role change (Admin): pure helpers for the Change role dialog.

export const ROLES = ['MEMBER', 'LIBRARIAN', 'ADMIN']

// Who may open the dialog: an Admin, on someone else's account (BR-3).
export const canChangeRole = (viewerRole, viewerId, user) =>
  viewerRole === 'ADMIN' && Boolean(user) && user.id !== viewerId

const hasMemberRecords = (user) =>
  user.activeLoanCount > 0 ||
  user.pendingReservationCount > 0 ||
  user.outstandingFines > 0

// The notes shown before confirming a move from user.role to next, as
// i18n keys under users:role.note.
export function roleChangeNotes(user, next) {
  if (!user || !next || next === user.role) return []
  const notes = []
  if (next === 'ADMIN') notes.push('toAdmin')
  if (user.role === 'ADMIN') notes.push('fromAdmin')
  if (next === 'MEMBER') notes.push('toMember')
  if (user.role === 'MEMBER' && hasMemberRecords(user))
    notes.push('memberRecords')
  return notes
}

// A note is a warning when the person gains or loses admin rights.
export const isWarning = (note) => note === 'toAdmin' || note === 'fromAdmin'
