import http from 'node:http'
import { host, port } from './config/server.js'
import { healthCheck } from './common/health.js'
import { startCollaboration } from './moudle-collaboration/api/index.js'
import { closeStorage } from './moudle-spreadsheet/api/index.js'

const server = http.createServer(healthCheck)
const stopCollaboration = startCollaboration(server)
server.on('error', (error) => {
  console.error('Yjs server failed:', error.message)
  process.exit(1)
})
server.listen(port, host, () => {
  console.log(`Yjs server listening on ${host}:${port}`)
})

let stopping = false
async function stop() {
  if (stopping) return
  stopping = true
  server.close()
  try {
    await stopCollaboration()
    await closeStorage()
    process.exit(0)
  } catch (error) {
    console.error('Failed to close Yjs persistence:', error)
    process.exit(1)
  }
}

process.on('SIGINT', stop)
process.on('SIGTERM', stop)
