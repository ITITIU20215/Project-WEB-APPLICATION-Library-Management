import client from './client.js'

const data = (r) => r.data

export const searchUsers = (params) =>
  client.get('/users', { params }).then(data)
export const getUser = (id) => client.get(`/users/${id}`).then(data)
export const createStaff = (body) => client.post('/users', body).then(data)
export const changeRole = (id, role) =>
  client.patch(`/users/${id}/role`, { role }).then(data)
export const changeStatus = (id, status) =>
  client.patch(`/users/${id}/status`, { status }).then(data)
