export function normalizeBarcode(raw) {
  return String(raw ?? '')
    .trim()
    .toUpperCase()
}
