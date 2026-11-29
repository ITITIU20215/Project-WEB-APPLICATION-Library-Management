import { tokens } from '../../theme/tokens.js'

const LETTER = /^\p{L}/u

// Up to two initials from the words that start with a letter.
export function coverInitials(title) {
  const words = String(title ?? '')
    .split(/\s+/)
    .filter((w) => LETTER.test(w))
  const initials = words
    .slice(0, 2)
    .map((w) => w[0].toLocaleUpperCase('vi'))
    .join('')
  return initials || '?'
}

export function coverColor(categoryId) {
  const n = Number.isInteger(categoryId) && categoryId > 0 ? categoryId - 1 : 0
  return tokens.cover[n % tokens.cover.length]
}
