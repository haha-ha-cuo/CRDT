import http from 'node:http'
import { host, port, springUrl } from './config/server.js'
import { healthCheck } from './common/health.js'
import { startCollaboration } from './moudle-collaboration/api/index.js'
import { getDocumentState } from './moudle-spreadsheet/api/index.js'

const server = http.createServer((request, response) => {
  if (springUrl && request.method === 'GET' && request.url.startsWith('/documents/')) {
    return getDocumentState(request, response)
  }
  if (request.url === '/' || request.url === '/health') return healthCheck(request, response)
  response.writeHead(404)
  response.end()
})
const stopCollaboration = await startCollaboration(server)
server.on('error', (error) => {
  console.error('Yjs server failed:', error.message)
  process.exit(1)
})
server.listen(port, host, () => {
  const mode = springUrl ? 'Spring' : 'local'
  console.log(`Yjs server listening on ${host}:${port} (${mode})`)
})

let stopping = false
async function stop() {
  if (stopping) return
  stopping = true
  server.close()
  try {
    await stopCollaboration()
    process.exit(0)
  } catch (error) {
    console.error('Failed to close Yjs persistence:', error.message)
    process.exit(1)
  }
}

process.on('SIGINT', stop)
process.on('SIGTERM', stop)
