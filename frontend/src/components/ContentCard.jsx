import { Card } from 'antd'
import { tokens } from '../theme/tokens.js'

export default function ContentCard({
  title,
  extra,
  children,
  style,
  ...rest
}) {
  return (
    <Card
      size="small"
      title={
        title ? (
          <span
            style={{
              fontSize: 11.5,
              letterSpacing: '.06em',
              textTransform: 'uppercase',
              color: tokens.muted,
              fontWeight: 600,
            }}
          >
            {title}
          </span>
        ) : undefined
      }
      extra={extra}
      style={{ marginBottom: 16, ...style }}
      {...rest}
    >
      {children}
    </Card>
  )
}
