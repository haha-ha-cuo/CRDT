import http from 'node:http'
import { getPersistence, setupWSConnection } from '@y/websocket-server/utils'
import { WebSocketServer } from 'ws'

const host = process.env.HOST || 'localhost'
const port = Number(process.env.PORT || 1234)

if (!Number.isInteger(port) || port < 1 || port > 65535) {
  throw new Error('PORT must be an integer between 1 and 65535')
}

const server = http.createServer((_request, response) => {
  response.writeHead(200, { 'Content-Type': 'text/plain; charset=utf-8' })
  response.end('okay')
})
const sockets = new WebSocketServer({ server })

sockets.on('connection', setupWSConnection)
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
  for (const client of sockets.clients) client.terminate()
  sockets.close()
  server.close()
  try {
    await getPersistence()?.provider.destroy()
    process.exit(0)
  } catch (error) {
    console.error('Failed to close Yjs persistence:', error)
    process.exit(1)
  }
}

process.on('SIGINT', stop)
process.on('SIGTERM', stop)
