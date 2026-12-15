import { attachWebSocket } from '../controller/websocket.js'
import { closeConnections } from '../service/connections.js'
import { RoomService } from '../service/rooms.js'

export async function startCollaboration(server) {
  const rooms = new RoomService()
  const { sockets, detach } = attachWebSocket(server, rooms)
  return async () => {
    detach()
    await closeConnections(sockets)
    await rooms.stop()
  }
}
