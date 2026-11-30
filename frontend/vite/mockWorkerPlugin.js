import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'

const WORKER_FILE = 'mockServiceWorker.js'
const MOCK_MODES = ['development', 'demo']
const workerPath = fileURLToPath(
  new URL(`../mock-public/${WORKER_FILE}`, import.meta.url),
)

/**
 * Serves the MSW worker script in dev and emits it in the demo build.
 * Any other mode (api, production) gets nothing.
 */
export function mockWorkerPlugin() {
  let mode = 'production'
  let command = 'serve'

  return {
    name: 'mock-worker',
    configResolved(config) {
      mode = config.mode
      command = config.command
    },
    configureServer(server) {
      if (!MOCK_MODES.includes(mode)) return
      server.middlewares.use(`/${WORKER_FILE}`, (_req, res) => {
        res.setHeader('Content-Type', 'text/javascript')
        res.setHeader('Service-Worker-Allowed', '/')
        res.end(readFileSync(workerPath))
      })
    },
    generateBundle() {
      if (command !== 'build' || mode !== 'demo') return
      this.emitFile({
        type: 'asset',
        fileName: WORKER_FILE,
        source: readFileSync(workerPath),
      })
    },
  }
}
