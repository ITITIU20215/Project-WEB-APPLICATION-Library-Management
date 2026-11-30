import client from './client.js'

const data = (r) => r.data

export const myFines = (status) =>
  client
    .get('/me/fines', { params: status ? { status } : undefined })
    .then(data)
export const listFines = (params) => client.get('/fines', { params }).then(data)
export const getFine = (id) => client.get(`/fines/${id}`).then(data)
export const recordPayment = (id, { amount, method }) =>
  client.post(`/fines/${id}/payments`, { amount, method }).then(data)
export const waiveFine = (id, reason) =>
  client.post(`/fines/${id}/waive`, { reason }).then(data)
export const memberFineSummary = (userId) =>
  client.get(`/users/${userId}/fines/summary`).then(data)
