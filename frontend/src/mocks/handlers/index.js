import { authHandlers } from './auth.js'
import { settingsHandlers } from './settings.js'

export const handlers = [...authHandlers, ...settingsHandlers]
