import { nowIso } from './clock.js'

const REASONS = {
  400: 'Bad Request',
  401: 'Unauthorized',
  403: 'Forbidden',
  404: 'Not Found',
  409: 'Conflict',
}

export class MockError extends Error {
  constructor(status, message, { code, params, fieldErrors } = {}) {
    super(message)
    this.name = 'MockError'
    this.status = status
    this.code = code
    this.params = params
    this.fieldErrors = fieldErrors ?? []
  }
}

export function errorBody(err, path) {
  const body = {
    timestamp: nowIso(),
    status: err.status,
    error: REASONS[err.status] ?? 'Error',
    message: err.message,
    path,
    fieldErrors: err.fieldErrors ?? [],
  }
  if (err.code) body.code = err.code
  if (err.params) body.params = err.params
  return body
}
