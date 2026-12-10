// Pure: t and exists(key) are injected so this runs under node --test.
export function errorMessage(err, t, exists) {
  if (!err?.response) return t('errors:network')
  const data = err.response.data
  const key = data?.code ? `errors:${data.code}` : null
  if (key && exists(key)) return t(key, data.params)
  // A role check (403 without a code) only says "Access denied" in English.
  if (err.response.status === 403) return t('errors:forbidden')
  if (data?.message) return data.message
  return t('errors:unknown')
}

export const toFormFields = (fieldErrors) =>
  (fieldErrors ?? []).map(({ field, message }) => ({
    name: field,
    errors: [message],
  }))
