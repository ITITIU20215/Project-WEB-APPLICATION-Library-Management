import { setupWorker } from 'msw/browser'
import { pinLibraryToday } from '../utils/format.js'
import { MOCK_TODAY } from './clock.js'
import { handlers } from './handlers/index.js'

export async function startMocks() {
  // Pages compute "today" too (pickup deadlines, chart end, file names);
  // keep it on the mock's fixed day, not the browser's.
  pinLibraryToday(MOCK_TODAY)
  await setupWorker(...handlers).start({
    serviceWorker: { url: `${import.meta.env.BASE_URL}mockServiceWorker.js` },
    onUnhandledRequest: 'bypass',
    quiet: true,
  })
}
