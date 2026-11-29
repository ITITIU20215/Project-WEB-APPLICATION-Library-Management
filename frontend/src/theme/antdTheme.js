import { tokens } from './tokens.js'

export const antdTheme = {
  token: {
    colorPrimary: tokens.primary,
    colorLink: tokens.link,
    colorBgLayout: tokens.pageBg,
    colorBorderSecondary: tokens.line,
    colorText: tokens.text,
    colorTextSecondary: tokens.muted,
    borderRadius: 6,
    fontFamily: '"Be Vietnam Pro", system-ui, "Segoe UI", sans-serif',
  },
  components: {
    Layout: {
      headerBg: tokens.headerBg,
      siderBg: 'transparent',
      bodyBg: tokens.pageBg,
      headerHeight: 60,
      headerPadding: '0 16px',
    },
    Menu: {
      darkItemBg: 'transparent',
      darkSubMenuItemBg: 'transparent',
      darkItemColor: '#FFFFFF',
      darkItemSelectedBg: 'rgba(255,255,255,.18)',
      darkItemSelectedColor: '#FFFFFF',
      darkItemHoverBg: 'rgba(255,255,255,.12)',
      darkGroupTitleColor: 'rgba(255,255,255,.85)',
    },
    Table: { headerBg: '#F3F8FC' },
  },
}
