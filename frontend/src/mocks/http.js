import { HttpResponse, delay } from 'msw'
import { MockError, errorBody } from './errors.js'

export const api = (path) => '*/api/v1' + path

export function handle(resolver) {
  return async (info) => {
    if (!globalThis.__MOCK_NO_DELAY) {
      await delay(150 + Math.floor(Math.random() * 250))
    }
    try {
      return await resolver(info)
    } catch (err) {
      if (err instanceof MockError) {
        const path = new URL(info.request.url).pathname
        return HttpResponse.json(errorBody(err, path), { status: err.status })
      }
      throw err
    }
  }
}
