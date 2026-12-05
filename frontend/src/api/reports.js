import client from './client.js'

const get = (path, params) => client.get(path, { params }).then((r) => r.data)

export const getDashboard = () => get('/reports/dashboard')

// month: 'yyyy-MM'; omitted means the current month.
export const getCirculation = (month) =>
  get('/reports/circulation', month ? { month } : undefined)

// { page, size }
export const getOverdue = (params) => get('/reports/overdue', params)

// { month } or { from, to }, plus { limit } (default 10, max 50).
export const getTopBooks = (params) => get('/reports/top-books', params)

// { month } or { from, to }, plus { page, size }.
export const getActiveMembers = (params) =>
  get('/reports/active-members', params)
