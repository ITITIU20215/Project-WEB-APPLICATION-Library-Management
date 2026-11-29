import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'
import { mockWorkerPlugin } from './vite/mockWorkerPlugin.js'

// https://vite.dev/config/
export default defineConfig(() => ({
  plugins: [react(), mockWorkerPlugin()],
  server: {
    port: 5173,
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
}))
