import { once } from 'node:events'

export function closeConnections(sockets) {
  const closed = once(sockets, 'close')
  sockets.close()
  for (const client of sockets.clients) client.terminate()
  return closed
}
