import client from './client.js'

export const listWishlist = () => client.get('/me/wishlist').then((r) => r.data)
export const addToWishlist = (bookId) => client.put(`/me/wishlist/${bookId}`)
export const removeFromWishlist = (bookId) =>
  client.delete(`/me/wishlist/${bookId}`)
