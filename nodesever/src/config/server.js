function positiveInt(name, fallback) {
  const value = Number(process.env[name] ?? fallback)
  if (!Number.isSafeInteger(value) || value < 1 || value > 2_147_483_647) {
    throw new Error(`${name} must be a positive integer`)
  }
  return value
}

export const host = process.env.HOST || 'localhost'
export const port = positiveInt('PORT', 1234)
if (port > 65535) throw new Error('PORT must be between 1 and 65535')

export const springUrl = process.env.SPRING_BASE_URL?.trim().replace(/\/+$/, '')
export const serviceToken = process.env.CRDT_NODE_SERVICE_TOKEN?.trim()
if (Boolean(springUrl) !== Boolean(serviceToken)) {
  throw new Error('SPRING_BASE_URL and CRDT_NODE_SERVICE_TOKEN must be configured together')
}
if (springUrl) {
  const url = new URL(springUrl)
  if (!['http:', 'https:'].includes(url.protocol) || url.username || url.password || url.search || url.hash) {
    throw new Error('Invalid SPRING_BASE_URL')
  }
}

export const timeoutMs = positiveInt('SPRING_TIMEOUT_MS', 5000)
export const checkIntervalMs = positiveInt('ROOM_CHECK_MS', 15000)
export const snapshotInterval = positiveInt('SNAPSHOT_EVERY_UPDATES', 100)
