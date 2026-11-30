import { Card, Progress, Statistic } from 'antd'
import { Link } from 'react-router'
import { tokens } from '../theme/tokens.js'

// progress = { value, max, warnAt? }: amber from warnAt, red once max is reached.
export default function KpiCard({ label, value, hint, progress, to }) {
  const full = progress != null && progress.value >= progress.max
  const warn = progress?.warnAt != null && progress.value >= progress.warnAt
  const stroke = full
    ? tokens.status.danger.fg
    : warn
      ? tokens.status.warning.fg
      : tokens.primary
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
          strokeColor={stroke}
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
