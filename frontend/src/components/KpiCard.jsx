import { Card, Progress, Statistic } from 'antd'
import { Link } from 'react-router'
import { tokens } from '../theme/tokens.js'

export default function KpiCard({ label, value, hint, progress, to }) {
  const warn = progress?.warnAt != null && progress.value >= progress.warnAt
  const body = (
    <Card size="small" hoverable={Boolean(to)} style={{ height: '100%' }}>
      <Statistic
        title={
          <span
            style={{
              fontSize: 11.5,
              letterSpacing: '.06em',
              textTransform: 'uppercase',
            }}
          >
            {label}
          </span>
        }
        value={value}
      />
      {progress && (
        <Progress
          percent={Math.min(100, (progress.value / progress.max) * 100)}
          showInfo={false}
          size="small"
          strokeColor={warn ? tokens.status.danger.fg : tokens.primary}
        />
      )}
      {hint && (
        <div style={{ color: tokens.muted, fontSize: 12, marginTop: 4 }}>
          {hint}
        </div>
      )}
    </Card>
  )
  return to ? (
    <Link to={to} style={{ display: 'block', height: '100%' }}>
      {body}
    </Link>
  ) : (
    body
  )
}
