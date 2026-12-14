import { setTimeout as delay } from 'node:timers/promises'
import { ServiceError } from '../common/errors.js'
import { serviceToken, springUrl, timeoutMs } from '../config/server.js'

export async function request(path, credentials, method = 'GET', data) {
  const headers = {
    Authorization: credentials.authorization,
    'X-Service-Token': serviceToken,
  }
  if (credentials.documentToken) headers['X-Document-Token'] = credentials.documentToken
  if (data) headers['Content-Type'] = 'application/json'
  const body = data && JSON.stringify(data)

  for (let attempt = 0; ; attempt++) {
    try {
      const response = await fetch(springUrl + path, {
        method,
        headers,
        body,
        redirect: 'error',
        signal: AbortSignal.timeout(timeoutMs),
      })
      if (!response.ok) {
        await response.body?.cancel()
        throw new ServiceError(response.status, 'Spring rejected request')
      }
      const result = await response.json()
      if (result.code !== 0 || !result.data) throw new ServiceError(502, 'Invalid Spring response')
      return result.data
    } catch (error) {
      if (error.status < 500) throw error
      if (attempt >= 2) throw new ServiceError(503, 'Spring unavailable')
      await delay(100 * 2 ** attempt)
    }
  }
}
