import { readdirSync, readFileSync, existsSync } from 'node:fs'
import { join } from 'node:path'

const DIST = 'dist'
const MARKERS = ['mockServiceWorker', '[MSW]', 'member@demo.local']

function walk(dir) {
  return readdirSync(dir, { withFileTypes: true }).flatMap((entry) => {
    const full = join(dir, entry.name)
    return entry.isDirectory() ? walk(full) : [full]
  })
}

if (!existsSync(DIST)) {
  console.error('dist/ is missing: run `npm run build` first')
  process.exit(1)
}

const problems = []
for (const file of walk(DIST)) {
  if (file.endsWith('mockServiceWorker.js')) {
    problems.push(`${file}: mock worker file present`)
    continue
  }
  const text = readFileSync(file, 'latin1')
  for (const marker of MARKERS) {
    if (text.includes(marker)) problems.push(`${file}: contains "${marker}"`)
  }
}

if (problems.length) {
  console.error(problems.join('\n'))
  process.exit(1)
}
console.log('dist is clean')
