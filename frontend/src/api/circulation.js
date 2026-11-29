import client from './client.js'

const data = (r) => r.data

export const checkout = ({ memberId, barcode }) =>
  client.post('/loans', { memberId, barcode }).then(data)
export const returnCopy = (barcode) =>
  client.post('/loans/return', { barcode }).then(data)
export const renewLoan = (id) => client.post(`/loans/${id}/renew`).then(data)
export const listLoans = (params) => client.get('/loans', { params }).then(data)
export const getLoan = (id) => client.get(`/loans/${id}`).then(data)
export const myLoans = (params) =>
  client.get('/me/loans', { params }).then(data)
