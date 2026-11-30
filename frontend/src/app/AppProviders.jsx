import { Suspense } from 'react'
import { App as AntApp, ConfigProvider, Spin } from 'antd'
import viVN from 'antd/locale/vi_VN'
import enUS from 'antd/locale/en_US'
import { AuthProvider } from '../context/AuthContext.jsx'
import { useLanguage } from '../i18n/useLanguage.js'
import { antdTheme } from '../theme/antdTheme.js'

export function PageSpinner() {
  return (
    <div style={{ display: 'grid', placeItems: 'center', minHeight: '100vh' }}>
      <Spin size="large" />
    </div>
  )
}

export default function AppProviders({ children }) {
  const { lang } = useLanguage()
  return (
    <ConfigProvider theme={antdTheme} locale={lang === 'en' ? enUS : viVN}>
      <AntApp>
        <AuthProvider>
          <Suspense fallback={<PageSpinner />}>{children}</Suspense>
        </AuthProvider>
      </AntApp>
    </ConfigProvider>
  )
}
