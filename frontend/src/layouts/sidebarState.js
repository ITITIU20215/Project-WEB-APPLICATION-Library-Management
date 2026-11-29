export const SIDEBAR_KEY = 'lib.sidebarCollapsed'

// Stored choice wins; otherwise collapsed below 1024 px. Never throws.
export function readCollapsed(storage, width) {
  try {
    const stored = storage.getItem(SIDEBAR_KEY)
    if (stored === 'true') return true
    if (stored === 'false') return false
  } catch {
    // storage blocked: fall through to the width default
  }
  return width < 1024
}

export function writeCollapsed(storage, value) {
  try {
    storage.setItem(SIDEBAR_KEY, String(Boolean(value)))
  } catch {
    // storage blocked: the choice just won't be remembered
  }
}
