import { useCallback, useEffect, useState } from 'react'

// Runs fn() whenever deps change (or reload() is called). Results of
// superseded calls are ignored. While a new call is in flight, data keeps the
// previous result so tables can show an overlay instead of blanking.
export function useApi(fn, deps = []) {
  const [tick, setTick] = useState(0)
  const [result, setResult] = useState({ key: null, data: null, error: null })
  const key = JSON.stringify([...deps, tick])

  useEffect(() => {
    let cancelled = false
    Promise.resolve()
      .then(() => fn())
      .then(
        (data) => {
          if (!cancelled) setResult({ key, data, error: null })
        },
        (error) => {
          if (!cancelled) setResult((prev) => ({ ...prev, key, error }))
        },
      )
    return () => {
      cancelled = true
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [key])

  const reload = useCallback(() => setTick((n) => n + 1), [])
  const loading = result.key !== key
  return {
    data: result.data,
    error: loading ? null : result.error,
    loading,
    reload,
  }
}
