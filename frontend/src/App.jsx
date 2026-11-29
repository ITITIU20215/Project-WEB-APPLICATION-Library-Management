import { RouterProvider } from 'react-router'
import AppProviders from './app/AppProviders.jsx'
import { router } from './app/routes.jsx'

export default function App() {
  return (
    <AppProviders>
      <RouterProvider router={router} />
    </AppProviders>
  )
}
