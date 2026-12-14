import { WebSocketServer } from 'ws'
import { springUrl } from '../../config/server.js'
import { attachWebSocket } from '../controller/websocket.js'
import { closeConnections } from '../service/connections.js'
import { RoomService } from '../service/rooms.js'

export async function startCollaboration(server) {
  if (!springUrl) {
    const { setupWSConnection, getPersistence } = await import('@y/websocket-server/utils')
    const sockets = new WebSocketServer({ server })
    sockets.on('connection', setupWSConnection)
    return async () => {
      await closeConnections(sockets)
      await getPersistence()?.provider.destroy()
    }
  }

  const rooms = new RoomService()
  const { sockets, detach } = attachWebSocket(server, rooms)
  return async () => {
    detach()
    await closeConnections(sockets)
    await rooms.stop()
  }
}
