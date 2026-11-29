import client from './client.js'

export const listSettings = () => client.get('/settings').then((r) => r.data)
export const updateSetting = (key, value) =>
  client
    .put(`/settings/${encodeURIComponent(key)}`, { value })
    .then((r) => r.data)
