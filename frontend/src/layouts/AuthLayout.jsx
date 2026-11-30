import { Outlet } from 'react-router'
import { BrandBlock, LanguageSwitch } from './Header.jsx'
import './layout.css'

export default function AuthLayout() {
  return (
    <div className="auth-layout">
      <header className="app-header" style={{ background: '#fff' }}>
        <div className="app-header__left">
          <BrandBlock />
        </div>
        <LanguageSwitch />
      </header>
      <main className="auth-layout__main">
        <Outlet />
      </main>
    </div>
  )
}
