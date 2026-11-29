import { authHandlers } from './auth.js'
import { catalogHandlers } from './catalog.js'
import { inventoryHandlers } from './inventory.js'
import { reviewHandlers } from './reviews.js'
import { searchHandlers } from './search.js'
import { settingsHandlers } from './settings.js'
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
]
