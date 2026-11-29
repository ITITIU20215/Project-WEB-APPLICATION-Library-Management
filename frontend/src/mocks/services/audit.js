import { nowIso } from '../clock.js'

export const nextIdIn = (list) =>
  list.reduce((max, item) => Math.max(max, item.id ?? 0), 0) + 1

// Append-only audit trail (F10 reads db.auditLogs).
export function audit(
  db,
  { actorId = null, action, entityType, entityId = null, details = null },
) {
  const entry = {
    id: nextIdIn(db.auditLogs),
    actorId,
    action,
    entityType,
    entityId,
    details,
    createdAt: nowIso(),
  }
  db.auditLogs.push(entry)
  return entry
}
