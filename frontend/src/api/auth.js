import client from './client.js'

export const login = ({ email, password }) =>
  client.post('/auth/login', { email, password }).then((r) => r.data)
export const register = (data) =>
  client.post('/auth/register', data).then((r) => r.data)
export const getMe = () => client.get('/auth/me').then((r) => r.data)
export const updateMe = (data) =>
  client.put('/auth/me', data).then((r) => r.data)
export const changePassword = (data) =>
  client.put('/auth/me/password', data).then((r) => r.data)
