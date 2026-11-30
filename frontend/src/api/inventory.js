import client from './client.js'

const data = (r) => r.data

export const listCopies = (bookId) =>
  client.get(`/books/${bookId}/copies`).then(data)
export const addCopies = (bookId, copies) =>
  client.post(`/books/${bookId}/copies`, { copies }).then(data)
export const getCopyByBarcode = (barcode) =>
  client
    .get(`/copies/barcode/${encodeURIComponent(String(barcode).trim())}`)
    .then(data)
export const updateCopy = (id, body) =>
  client.put(`/copies/${id}`, body).then(data)
export const changeCopyStatus = (id, status) =>
  client.patch(`/copies/${id}/status`, { status }).then(data)
export const deleteCopy = (id) => client.delete(`/copies/${id}`).then(data)
