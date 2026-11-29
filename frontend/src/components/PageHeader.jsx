import { Breadcrumb, Space, Typography } from 'antd'

export default function PageHeader({
  title,
  subtitle,
  breadcrumb = [],
  actions,
}) {
  return (
    <div style={{ marginBottom: 16 }}>
      {breadcrumb.length > 0 && (
        <Breadcrumb
          style={{ fontSize: 12, marginBottom: 4 }}
          items={breadcrumb.map((label) => ({ title: label }))}
        />
      )}
      <div
        style={{
          display: 'flex',
          flexWrap: 'wrap',
          alignItems: 'center',
          justifyContent: 'space-between',
          gap: 12,
        }}
      >
        <div>
          <Typography.Title level={1} style={{ margin: 0, fontSize: 20 }}>
            {title}
          </Typography.Title>
          {subtitle && (
            <Typography.Text type="secondary">{subtitle}</Typography.Text>
          )}
        </div>
        {actions && <Space wrap>{actions}</Space>}
      </div>
    </div>
  )
}
