import { CheckCircleFilled } from '@ant-design/icons'
import { useTranslation } from 'react-i18next'
import logo from '../../assets/hcmiu-logo.svg'
import { tokens } from '../../theme/tokens.js'

export default function BrandPanel() {
  const { t } = useTranslation(['auth', 'common'])
  return (
    <div
      className="auth-card__brand"
      style={{ background: tokens.loginGradient }}
    >
      <img className="auth-card__logo" src={logo} alt="" />
      <div>
        <p className="auth-card__brand-name">{t('common:app.name')}</p>
        <p className="auth-card__purpose">{t('auth:purpose')}</p>
      </div>
      <ul className="auth-card__benefits">
        {['realtime', 'renewHold', 'emailReminder'].map((k) => (
          <li key={k}>
            <CheckCircleFilled aria-hidden style={{ marginTop: 4 }} />
            <span>{t(`auth:benefit.${k}`)}</span>
          </li>
        ))}
      </ul>
    </div>
  )
}
