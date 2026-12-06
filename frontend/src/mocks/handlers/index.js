import { auditHandlers } from './audit.js'
import { authHandlers } from './auth.js'
import { catalogHandlers } from './catalog.js'
import { circulationHandlers } from './circulation.js'
import { fineHandlers } from './fines.js'
import { inventoryHandlers } from './inventory.js'
import { notificationHandlers } from './notifications.js'
import { reportHandlers } from './reports.js'
import { reservationHandlers } from './reservations.js'
import { reviewHandlers } from './reviews.js'
import { searchHandlers } from './search.js'
import { settingsHandlers } from './settings.js'
import { userHandlers } from './users.js'
import { wishlistHandlers } from './wishlist.js'

// searchHandlers must precede catalogHandlers so /books/search is not read as /books/:id.
export const handlers = [
  ...authHandlers,
  ...settingsHandlers,
  ...searchHandlers,
  ...catalogHandlers,
  ...inventoryHandlers,
  ...reviewHandlers,
  ...wishlistHandlers,
  ...circulationHandlers,
  ...reservationHandlers,
  ...fineHandlers,
  ...notificationHandlers,
  ...userHandlers,
  ...auditHandlers,
  ...reportHandlers,
]
