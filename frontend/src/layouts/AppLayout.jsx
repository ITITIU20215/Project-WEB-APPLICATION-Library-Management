import { useEffect, useState } from 'react'
import { Grid, Layout } from 'antd'
import { Outlet, useLocation } from 'react-router'
import Footer from './Footer.jsx'
import Header from './Header.jsx'
import Sidebar from './Sidebar.jsx'
import { readCollapsed, writeCollapsed } from './sidebarState.js'
import './layout.css'

function getStorage() {
  try {
    return window.localStorage
  } catch {
    return { getItem: () => null, setItem: () => {} }
  }
}

export default function AppLayout() {
  const { pathname } = useLocation()
  const screens = Grid.useBreakpoint()
  const isMobile = screens.md === false
  const [collapsed, setCollapsed] = useState(() =>
    readCollapsed(getStorage(), window.innerWidth),
  )
  const [drawerOpen, setDrawerOpen] = useState(false)

  useEffect(() => {
    // close the drawer when navigating or leaving mobile width
    // eslint-disable-next-line react-hooks/set-state-in-effect
    setDrawerOpen(false)
  }, [pathname, isMobile])

  const toggle = () => {
    if (isMobile) {
      setDrawerOpen((o) => !o)
      return
    }
    const next = !collapsed
    setCollapsed(next)
    writeCollapsed(getStorage(), next)
  }

  const fade = pathname.startsWith('/desk') ? undefined : 'route-fade'

  return (
    <Layout>
      <Header onToggleMenu={toggle} />
      <Layout className="app-body" hasSider={!isMobile}>
        <Sidebar
          isMobile={isMobile}
          collapsed={collapsed}
          onToggle={toggle}
          drawerOpen={drawerOpen}
          onDrawerClose={() => setDrawerOpen(false)}
        />
        <Layout.Content className="app-content">
          <main className="app-main">
            <div key={pathname} className={fade}>
              <Outlet />
            </div>
          </main>
          <Footer />
        </Layout.Content>
      </Layout>
    </Layout>
  )
}
