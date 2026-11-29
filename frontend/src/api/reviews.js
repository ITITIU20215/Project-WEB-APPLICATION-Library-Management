import client from './client.js'

const data = (r) => r.data

export const listReviews = (bookId, params) =>
  client.get(`/books/${bookId}/reviews`, { params }).then(data)
export const createReview = (bookId, body) =>
  client.post(`/books/${bookId}/reviews`, body).then(data)
export const updateReview = (id, body) =>
  client.put(`/reviews/${id}`, body).then(data)
export const deleteReview = (id) => client.delete(`/reviews/${id}`).then(data)
