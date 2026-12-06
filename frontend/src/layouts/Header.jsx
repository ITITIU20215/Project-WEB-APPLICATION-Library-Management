import { App, Avatar, Button, Dropdown, Grid, Space } from 'antd'
import { MenuOutlined } from '@ant-design/icons'
import { Link, useLocation, useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { useAuth } from '../context/AuthContext.jsx'
import NotificationBell from '../features/notifications/NotificationBell.jsx'
import { tokens } from '../theme/tokens.js'
import { BrandBlock, LanguageSwitch } from './Brand.jsx'

const isMock =
  import.meta.env.MODE === 'development' || import.meta.env.MODE === 'demo'

function initials(name = '') {
  const parts = name.trim().split(/\s+/).filter(Boolean)
  if (!parts.length) return '?'
  const text = parts.length === 1 ? parts[0][0] : parts[0][0] + parts.at(-1)[0]
  return text.toUpperCase()
}

export default function Header({ onToggleMenu }) {
  const { t } = useTranslation('nav')
  const { t: tAuth } = useTranslation('auth')
  const { user, role, logout } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()
  const { message } = App.useApp()
  const screens = Grid.useBreakpoint()
  const isMobile = screens.md === false

  const redirect = encodeURIComponent(location.pathname + location.search)

  // `from` makes this protected page go to / (not /login?redirect=…) even
  // while the next page is still loading.
  const onLogout = () => {
    logout({ from: location.pathname })
    message.success(tAuth('toast.loggedOut'), 3)
    navigate('/')
  }

  const onResetDemo = async () => {
    if (
      import.meta.env.MODE === 'development' ||
      import.meta.env.MODE === 'demo'
    ) {
      const { resetDb } = await import('../mocks/db.js')
      resetDb()
      logout({ from: location.pathname })
      message.success(t('header.resetDemoDone'), 3)
      navigate('/')
    }
  }

  const menuItems = [
    { key: 'account', label: t('header.account') },
    { key: 'password', label: t('header.changePassword') },
    { type: 'divider' },
    { key: 'logout', danger: true, label: t('header.logout') },
    ...(isMock
      ? [{ type: 'divider' }, { key: 'reset', label: t('header.resetDemo') }]
      : []),
  ]

  const onMenuClick = ({ key }) => {
    if (key === 'account') navigate('/account')
    else if (key === 'password') navigate('/account/password')
    else if (key === 'logout') onLogout()
    else if (key === 'reset') onResetDemo()
  }

  return (
    <header className="app-header" style={{ background: tokens.headerBg }}>
      <div className="app-header__left">
        <Button
          type="text"
          icon={<MenuOutlined />}
          aria-label={t('header.menuToggle')}
          onClick={onToggleMenu}
        />
        <BrandBlock />
      </div>
      <Space className="app-header__right" size={isMobile ? 6 : 12}>
        <LanguageSwitch />
        {role === 'MEMBER' && (
          <span className="app-header__bell-slot">
            <NotificationBell />
          </span>
        )}
        {user ? (
          <Dropdown
            menu={{ items: menuItems, onClick: onMenuClick }}
            trigger={['click']}
            placement="bottomRight"
          >
            <button type="button" className="app-header__user">
              <Avatar style={{ background: tokens.primary }}>
                {initials(user.fullName)}
              </Avatar>
              {!isMobile && (
                <span className="app-header__user-text">
                  <div className="app-header__user-name">{user.fullName}</div>
                  <div className="app-header__user-role">
                    {t(`role.${role}`)}
                  </div>
                </span>
              )}
            </button>
          </Dropdown>
        ) : (
          <>
            {!isMobile && (
              <Link to="/register">
                <Button>{t('header.register')}</Button>
              </Link>
            )}
            <Link to={`/login?redirect=${redirect}`}>
              <Button type="primary">{t('header.login')}</Button>
            </Link>
          </>
        )}
      </Space>
    </header>
  )
}
