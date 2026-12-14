import { attachWebSocket } from '../controller/websocket.js'
import { closeConnections } from '../service/connections.js'

export function startCollaboration(server) {
  const sockets = attachWebSocket(server)
  return () => closeConnections(sockets)
}
