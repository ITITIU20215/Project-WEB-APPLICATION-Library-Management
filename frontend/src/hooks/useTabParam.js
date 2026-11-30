import { useSearchParams } from 'react-router'

export function useTabParam(defaultKey) {
  const [params, setParams] = useSearchParams()
  const key = params.get('tab') || defaultKey
  const setKey = (next) => {
    const p = new URLSearchParams(params)
    p.set('tab', next)
    setParams(p, { replace: true })
  }
  return [key, setKey]
}
