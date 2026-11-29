import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'
import App from './App.jsx'

// Mock API runs only in `development` and `demo` modes. The inline check and
// dynamic import let Rollup drop the whole mock layer from other builds.
if (import.meta.env.MODE === 'development' || import.meta.env.MODE === 'demo') {
  await (await import('./mocks/browser.js')).startMocks()
}

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <App />
  </StrictMode>,
)
