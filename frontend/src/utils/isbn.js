// ISBN helpers shared by the book form and the mock API (F03 BR-1).

export const normalizeIsbn = (text) => String(text ?? '').replace(/[-\s]/g, '')

// ISBN-10 (last digit may be X) or ISBN-13, checksum verified.
export function isValidIsbn(raw) {
  const s = normalizeIsbn(raw).toUpperCase()
  if (/^\d{9}[\dX]$/.test(s)) {
    let sum = 0
    for (let i = 0; i < 10; i++)
      sum += (s[i] === 'X' ? 10 : Number(s[i])) * (10 - i)
    return sum % 11 === 0
  }
  if (/^\d{13}$/.test(s)) {
    let sum = 0
    for (let i = 0; i < 13; i++) sum += Number(s[i]) * (i % 2 ? 3 : 1)
    return sum % 10 === 0
  }
  return false
}
