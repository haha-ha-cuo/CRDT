import { setupWSConnection } from '@y/websocket-server/utils'
import { WebSocketServer } from 'ws'

export function attachWebSocket(server) {
  const sockets = new WebSocketServer({ server })
  sockets.on('connection', setupWSConnection)
  return sockets
}
