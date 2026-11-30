import { createSeed } from './seed.js'

export const db = createSeed()

export function resetDb() {
  const fresh = createSeed()
  for (const key of Object.keys(db)) delete db[key]
  Object.assign(db, fresh)
}

export function nextId(collection) {
  return (
    db[collection].reduce((max, item) => Math.max(max, item.id ?? 0), 0) + 1
  )
}
