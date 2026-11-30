import { Badge, Drawer, Layout, Menu } from 'antd'
import {
  AuditOutlined,
  BarcodeOutlined,
  BellOutlined,
  BookOutlined,
  ClockCircleOutlined,
  DashboardOutlined,
  DollarOutlined,
  SendOutlined,
  FileTextOutlined,
  HeartOutlined,
  RollbackOutlined,
  InboxOutlined,
  LineChartOutlined,
  MenuFoldOutlined,
  MenuUnfoldOutlined,
  ReadOutlined,
  SearchOutlined,
  SettingOutlined,
  SwapOutlined,
  TagsOutlined,
  TeamOutlined,
  TrophyOutlined,
  UserAddOutlined,
  UserSwitchOutlined,
} from '@ant-design/icons'
import { Link, useLocation, useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { useAuth } from '../context/AuthContext.jsx'
import { tokens } from '../theme/tokens.js'
import { menuFor, selectedPath } from './menu.js'
import { useMenuBadges } from '../features/notifications/useMenuBadges.js'

const ICONS = {
  AuditOutlined,
  BarcodeOutlined,
  BellOutlined,
  BookOutlined,
  ClockCircleOutlined,
  DashboardOutlined,
  DollarOutlined,
  SendOutlined,
  FileTextOutlined,
  HeartOutlined,
  RollbackOutlined,
  InboxOutlined,
  LineChartOutlined,
  ReadOutlined,
  SearchOutlined,
  SettingOutlined,
  SwapOutlined,
  TagsOutlined,
  TeamOutlined,
  TrophyOutlined,
  UserAddOutlined,
  UserSwitchOutlined,
}

function SidebarBody({ collapsed, onToggle, onNavigate, showCollapse }) {
  const { t } = useTranslation('nav')
  const { role } = useAuth()
  const { pathname } = useLocation()
  const navigate = useNavigate()
  const badges = useMenuBadges()
  const groups = menuFor(role)

  const items = groups.flatMap((g, idx) => {
    const group = {
      type: 'group',
      key: `group-${g.key}`,
      label: t(g.labelKey),
      children: g.items.map((i) => {
        const Icon = ICONS[i.icon]
        const count = i.badge ? badges[i.badge] : 0
        return {
          key: i.path,
          icon: Icon ? <Icon /> : null,
          label: (
            <>
              {t(i.labelKey)}
              {count > 0 && (
                <Badge count={count} size="small" style={{ marginLeft: 8 }} />
              )}
            </>
          ),
        }
      }),
    }
    return idx === 0
      ? [group]
      : [{ type: 'divider', key: `divider-${g.key}` }, group]
  })

  const selected = selectedPath(groups, pathname)

  return (
    <>
      <div className="sidebar-menu-wrap">
        <Menu
          theme="dark"
          mode="inline"
          inlineCollapsed={collapsed}
          items={items}
          selectedKeys={selected ? [selected] : []}
          onClick={({ key }) => {
            navigate(key)
            onNavigate?.()
          }}
        />
      </div>
      <div className="sidebar-footer">
        <Link
          to="/rules"
          className="sidebar-footer__btn"
          onClick={onNavigate}
          title={collapsed ? t('item.rules') : undefined}
        >
          <FileTextOutlined />
          {!collapsed && <span>{t('item.rules')}</span>}
        </Link>
        {showCollapse && (
          <button
            type="button"
            className="sidebar-footer__btn"
            onClick={onToggle}
            aria-label={t(collapsed ? 'sidebar.expand' : 'sidebar.collapse')}
            title={collapsed ? t('sidebar.expand') : undefined}
          >
            {collapsed ? <MenuUnfoldOutlined /> : <MenuFoldOutlined />}
            {!collapsed && <span>{t('sidebar.collapse')}</span>}
          </button>
        )}
      </div>
    </>
  )
}

export default function Sidebar({
  isMobile,
  collapsed,
  onToggle,
  drawerOpen,
  onDrawerClose,
}) {
  if (isMobile) {
    return (
      <Drawer
        placement="left"
        open={drawerOpen}
        onClose={onDrawerClose}
        size={260}
        rootClassName="sidebar-drawer"
        styles={{ body: { display: 'flex', flexDirection: 'column' } }}
      >
        <SidebarBody
          collapsed={false}
          onNavigate={onDrawerClose}
          showCollapse={false}
        />
      </Drawer>
    )
  }
  return (
    <Layout.Sider
      className="app-sider"
      collapsible
      trigger={null}
      collapsed={collapsed}
      width={232}
      collapsedWidth={64}
      style={{
        background: tokens.sidebarGradient,
        position: 'sticky',
        top: 60,
        height: 'calc(100vh - 60px)',
      }}
    >
      <SidebarBody collapsed={collapsed} onToggle={onToggle} showCollapse />
    </Layout.Sider>
  )
}
