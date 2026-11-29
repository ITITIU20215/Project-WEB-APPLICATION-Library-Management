import client from './client.js'

export const searchBooks = (params) =>
  client.get('/books/search', { params }).then((r) => r.data)
export const listCategoriesWithCounts = () =>
  client
    .get('/categories', { params: { withCounts: true } })
    .then((r) => r.data)
