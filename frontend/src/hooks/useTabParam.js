import { useSearchParams } from 'react-router'

export function useTabParam(defaultKey) {
  const [params, setParams] = useSearchParams()
  const key = params.get('tab') || defaultKey
  // Tabs share the page param, so a new tab starts on its first page.
  const setKey = (next) => {
    const p = new URLSearchParams(params)
    p.set('tab', next)
    p.delete('page')
    setParams(p, { replace: true })
  }
  return [key, setKey]
}
