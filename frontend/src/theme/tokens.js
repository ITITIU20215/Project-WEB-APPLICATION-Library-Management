export const tokens = {
  primary: '#2E3191',
  primaryHover: '#252878',
  accent: '#1C9ACC',
  link: '#0E7AA6',
  sidebarGradient:
    'linear-gradient(180deg, #167FAD 0%, #2E3191 65%, #1B1F4B 100%)',
  loginGradient:
    'linear-gradient(160deg, #167FAD 0%, #2E3191 65%, #1B1F4B 100%)',
  sidebarText: '#FFFFFF',
  sidebarGroup: 'rgba(255,255,255,.85)',
  sidebarActiveBg: 'rgba(255,255,255,.18)',
  headerBg: '#FFFFFF',
  headerLine: '#D5E5F1',
  pageBg: '#EAF4FB',
  surface: '#FFFFFF',
  line: '#D5E5F1',
  text: '#1F2340',
  muted: '#5B6475',
  // Book cover blocks (white initials), one per category in turn.
  cover: ['#2E3191', '#0E6E96', '#166534', '#92400E', '#9F1239'],
  // Chart series in fixed order (checkouts, returns). primary itself is too
  // dark for a line, so the first is a lighter step of the same indigo.
  chart: ['#4A4FC0', '#1C9ACC'],
  chartGrid: '#E4ECF3',
  status: {
    success: { bg: '#DCFCE7', fg: '#166534' },
    warning: { bg: '#FEF3C7', fg: '#92400E' },
    danger: { bg: '#FEE2E2', fg: '#991B1B' },
    info: { bg: '#DBEAFE', fg: '#1E40AF' },
  },
}

function channel(value) {
  const c = value / 255
  return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4
}

function luminance(hex) {
  const h = hex.replace('#', '')
  const [r, g, b] = [0, 2, 4].map((i) => parseInt(h.slice(i, i + 2), 16))
  return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)
}

// WCAG 2.x contrast ratio between two 6-digit hex colours.
export function contrastRatio(hexA, hexB) {
  const a = luminance(hexA)
  const b = luminance(hexB)
  return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05)
}
