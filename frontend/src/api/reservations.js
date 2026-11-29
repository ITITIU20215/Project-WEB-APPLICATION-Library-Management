import client from './client.js'

const data = (r) => r.data

export const placeHold = (bookId, memberId) =>
  client
    .post('/reservations', memberId == null ? { bookId } : { bookId, memberId })
    .then(data)
export const myReservations = (status) =>
  client
    .get('/me/reservations', { params: status ? { status } : undefined })
    .then(data)
export const cancelReservation = (id) =>
  client.delete(`/reservations/${id}`).then(data)
export const listReservations = (params) =>
  client.get('/reservations', { params }).then(data)
export const bookQueue = (bookId) =>
  client.get(`/books/${bookId}/reservations`).then(data)
