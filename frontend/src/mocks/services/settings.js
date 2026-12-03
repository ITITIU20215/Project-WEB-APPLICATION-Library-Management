import { MockError } from '../errors.js'
import { nowIso } from '../clock.js'
import { audit } from './audit.js'

function find(db, key) {
  const s = db.settings.find((x) => x.key === key)
  if (!s) throw new MockError(404, `Setting not found: ${key}`)
  return s
}

// The API sends values as strings so one DTO fits all types.
const toResponse = (s) => ({ ...s, value: String(s.value) })

export const getSetting = (db, key) => Number(find(db, key).value)

export const listSettings = (db) => db.settings.map(toResponse)

export const getSettingResponse = (db, key) => toResponse(find(db, key))

export function updateSetting(db, key, value, user = null) {
  const s = find(db, key)
  const text = String(value ?? '').trim()
  const num = Number(text)
  const bad = (message) =>
    new MockError(400, 'Validation failed', {
      fieldErrors: [{ field: 'value', message }],
    })
  if (!text || !Number.isFinite(num)) throw bad('must be a number')
  if (s.type === 'INT' && !Number.isInteger(num))
    throw bad('must be an integer')
  if (num < s.min || num > s.max)
    throw bad(`must be between ${s.min} and ${s.max}`)
  const previous = s.value
  s.value = num
  s.updatedAt = nowIso()
  s.updatedBy = user ? { id: user.id, fullName: user.fullName } : null
  audit(db, {
    actorId: user?.id ?? null,
    action: 'SETTING_CHANGED',
    entityType: 'SETTING',
    entityId: null,
    details: { key, from: String(previous), to: String(num) },
  })
  return toResponse(s)
}
