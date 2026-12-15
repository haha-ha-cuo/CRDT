import { STATUS_CODES } from 'node:http'
import { WebSocketServer } from 'ws'
import { authorize } from '../../client/admin.js'
import { parseRequest } from '../convert/handshake.js'
import { UserPermission } from '../model/UserPermission.js'

function reject(socket, status) {
  if (!socket.destroyed) {
    socket.end(`HTTP/1.1 ${status} ${STATUS_CODES[status]}\r\nConnection: close\r\nContent-Length: 0\r\n\r\n`)
  }
}

export function attachWebSocket(server, rooms) {
  const sockets = new WebSocketServer({
    noServer: true,
    maxPayload: 8 * 1024 * 1024,
    handleProtocols: (protocols) => protocols.has('gridly-v1') && 'gridly-v1',
  })
  const pending = new Set()
  const upgrade = async (request, socket, head) => {
    const onError = () => socket.destroy()
    socket.on('error', onError)
    pending.add(socket)
    try {
      const access = parseRequest(request)
      const permission = new UserPermission(await authorize(access.documentId, access.credentials))
      if (access.expectedRole && access.expectedRole !== permission.role) return reject(socket, 409)
      if (socket.destroyed) return
      sockets.handleUpgrade(request, socket, head, (ws) => {
        socket.off('error', onError)
        rooms.connect(ws, access, permission)
      })
    } catch (error) {
      reject(socket, error.status ?? 503)
    } finally {
      pending.delete(socket)
    }
  }
  server.on('upgrade', upgrade)
  return {
    sockets,
    detach() {
      server.off('upgrade', upgrade)
      for (const socket of pending) socket.destroy()
    },
  }
}
