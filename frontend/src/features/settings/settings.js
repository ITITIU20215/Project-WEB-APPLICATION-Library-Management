// F09 settings page: pure helpers (grouping, units, validation).

// BR-1 keys in the order the page shows them. `unit` picks the suffix.
export const SETTING_GROUPS = [
  {
    key: 'loans',
    items: [
      { key: 'loan.period.days', unit: 'days' },
      { key: 'loan.max.active', unit: 'books' },
      { key: 'loan.max.renewals', unit: 'times' },
    ],
  },
  {
    key: 'fines',
    items: [
      { key: 'fine.per.day', unit: 'money' },
      { key: 'fine.block.threshold', unit: 'money' },
    ],
  },
  { key: 'holds', items: [{ key: 'hold.pickup.days', unit: 'days' }] },
]

const KNOWN = new Map(
  SETTING_GROUPS.flatMap((g) => g.items.map((i) => [i.key, i])),
)

// Translation id of a setting key (translation keys cannot hold dots).
export const settingId = (key) => key.replaceAll('.', '_')

// The unit of a setting the page knows, or null for any other key.
export const settingUnit = (key) => KNOWN.get(key)?.unit ?? null

export const isKnownSetting = (key) => KNOWN.has(key)

// Puts the API's settings in their groups. A key the page does not know yet
// (a later migration) goes in an "other" group with the server's description,
// so it can still be edited.
export function groupSettings(settings) {
  const byKey = new Map((settings ?? []).map((s) => [s.key, s]))
  const groups = SETTING_GROUPS.map((g) => ({
    key: g.key,
    items: g.items
      .filter((i) => byKey.has(i.key))
      .map((i) => ({ ...byKey.get(i.key), unit: i.unit, known: true })),
  }))
  const other = (settings ?? [])
    .filter((s) => !KNOWN.has(s.key))
    .map((s) => ({ ...s, unit: null, known: false }))
  if (other.length) groups.push({ key: 'other', items: other })
  return groups.filter((g) => g.items.length > 0)
}

// The value as the input shows it: a number, or null if the server sent
// something that is not one.
export function toNumber(value) {
  if (value == null || String(value).trim() === '') return null
  const n = Number(value)
  return Number.isFinite(n) ? n : null
}

// Client-side check before PUT (BR-3); the server checks again.
// Returns null when valid, or { code, params } for the message.
export function checkValue(setting, value) {
  if (value == null || value === '') return { code: 'required' }
  const n = Number(value)
  if (!Number.isFinite(n)) return { code: 'number' }
  if (setting.type === 'INT' && !Number.isInteger(n)) return { code: 'integer' }
  const min = toNumber(setting.min)
  const max = toNumber(setting.max)
  if ((min != null && n < min) || (max != null && n > max))
    return { code: 'range', params: { min, max } }
  return null
}

// True when the draft differs from what the server holds. An emptied input
// counts as changed, so Save can say a value is needed.
export const isChanged = (setting, draft) =>
  toNumber(setting.value) !== toNumber(draft)

// The string the API takes (F09: values travel as strings).
export const toApiValue = (draft) => String(draft)
