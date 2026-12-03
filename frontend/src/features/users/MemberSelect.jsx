import { useEffect, useRef, useState } from 'react'
import { Select } from 'antd'
import { getUser, searchUsers } from '../../api/users.js'

const DEBOUNCE_MS = 300

// A member filter for staff lists: search-as-you-type over members (F02).
// `value` is a user id, so it can come from the URL; its name is fetched.
// `role={null}` searches every role (the audit log's actor filter).
export default function MemberSelect({
  value,
  onChange,
  placeholder,
  role = 'MEMBER',
}) {
  const [query, setQuery] = useState('')
  const [options, setOptions] = useState([])
  const [chosen, setChosen] = useState(null)
  const latest = useRef(0)

  useEffect(() => {
    const run = ++latest.current
    const timer = setTimeout(() => {
      searchUsers({
        q: query.trim() || undefined,
        role: role ?? undefined,
        size: 10,
      })
        .then((page) => {
          if (run === latest.current) setOptions(page.content ?? [])
        })
        .catch(() => {})
    }, DEBOUNCE_MS)
    return () => clearTimeout(timer)
  }, [query, role])

  useEffect(() => {
    if (!value || chosen?.id === value) return undefined
    let cancelled = false
    getUser(value)
      .then((u) => {
        if (!cancelled) setChosen(u)
      })
      .catch(() => {})
    return () => {
      cancelled = true
    }
  }, [value, chosen?.id])

  const list =
    chosen && chosen.id === value && !options.some((u) => u.id === value)
      ? [chosen, ...options]
      : options

  return (
    <Select
      showSearch
      allowClear
      className="filter-bar__wide"
      placeholder={placeholder}
      aria-label={placeholder}
      filterOption={false}
      onSearch={setQuery}
      value={value ?? undefined}
      onChange={(id) => {
        setChosen(list.find((u) => u.id === id) ?? null)
        onChange(id ?? null)
      }}
      options={list.map((u) => ({
        value: u.id,
        label: `${u.fullName} · ${u.email}`,
      }))}
    />
  )
}
