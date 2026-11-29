import axios from 'axios'

// VITE_API_BASE_URL is the backend origin only; empty means same origin (Vite proxy).
const client = axios.create({
  baseURL: `${import.meta.env.VITE_API_BASE_URL ?? ''}/api/v1`,
})

let token = null
let unauthorizedHandler = null

export const setAuthToken = (value) => {
  token = value || null
}

export const onUnauthorized = (callback) => {
  unauthorizedHandler = callback
}

client.interceptors.request.use((config) => {
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

client.interceptors.response.use(
  (response) => response,
  (error) => {
    const url = error.config?.url ?? ''
    const isLogin =
      url.endsWith('/auth/login') && error.config?.method === 'post'
    if (error.response?.status === 401 && !isLogin) unauthorizedHandler?.()
    return Promise.reject(error)
  },
)

export default client
