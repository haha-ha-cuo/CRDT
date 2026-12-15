import { Awareness, applyAwarenessUpdate, removeAwarenessStates } from 'y-protocols/awareness'
import { WebSocket } from 'ws'
import { authorize } from '../../client/admin.js'
import { checkIntervalMs } from '../../config/server.js'
import { checkDocument, checkpoint, commitUpdate, loadDocument } from '../../moudle-spreadsheet/api/index.js'
import { presenceFrame, readFrame, readPresence, syncReply, syncStart, updateFrame } from '../convert/protocol.js'
import { Connection } from '../model/Connection.js'
import { Room } from '../model/Room.js'
import { UserPermission } from '../model/UserPermission.js'

const maxBuffer = 16 * 1024 * 1024

function send(connection, bytes) {
  const { socket } = connection
  if (socket.readyState !== WebSocket.OPEN) return
  if (socket.bufferedAmount > maxBuffer) return socket.terminate()
  socket.send(bytes)
}

function broadcast(room, message) {
  for (const connection of room.connections) send(connection, message)
}

function sendPresence(room, connection) {
  const ids = Array.from(room.awareness.getStates().keys())
  if (ids.length) send(connection, presenceFrame(room.awareness, ids))
}

function updatePresence(room, connection, bytes) {
  // y-websocket 会回传其他成员的状态，只接收本连接自己的单条更新。
  const presence = readPresence(bytes, connection.permission.userId, room.documentId)
  if (!presence) return
  const { clientId, update } = presence
  if (connection.awarenessId === null) {
    for (const peer of room.connections) {
      if (peer.awarenessId === clientId) return
    }
    connection.awarenessId = clientId
  }
  if (connection.awarenessId !== clientId) return
  applyAwarenessUpdate(room.awareness, update, connection)
}

function invalidate(room, error) {
  if (room.invalid) return
  room.invalid = true
  const restored = error.status === 409
  for (const { socket } of room.connections) {
    socket.close(restored ? 4409 : 1011, restored ? 'Reload document' : 'Room unavailable')
  }
  if (!restored) console.error('Room unavailable:', error.status ?? 'invalid document data')
}

async function saveSnapshot(room, credentials, force = false) {
  try {
    await checkpoint(room.state, credentials, force)
  } catch (error) {
    if (error.status === 409) invalidate(room, error)
    else console.warn('Snapshot postponed, updates are persisted:', error.status ?? 'unknown')
  }
}

async function handleMessage(room, connection, bytes) {
  if (!room.connections.has(connection)) return
  let frame
  try {
    frame = readFrame(bytes)
    switch (frame.kind) {
      // The room queue reaches this frame only after all preceding writes have settled.
      case 'flush':
        return send(connection, bytes)
      case 'query':
        return sendPresence(room, connection)
      case 'presence':
        return updatePresence(room, connection, frame.payload)
      case 'vector':
        return send(connection, syncReply(room.state.doc, frame.payload))
      case 'update':
        if (!connection.permission.writable) return connection.socket.close(4403, 'Read only')
    }
  } catch {
    connection.socket.close(4400, 'Invalid Yjs frame')
    return
  }
  try {
    const changed = await commitUpdate(room.state, connection.credentials, connection.permission.userId, frame.payload)
    if (!changed) return
    broadcast(room, updateFrame(frame.payload))
    await saveSnapshot(room, connection.credentials)
  } catch (error) {
    if ([400, 401, 403].includes(error.status)) {
      connection.socket.close(4000 + error.status, 'Update rejected')
      return
    }
    throw error
  }
}

async function join(room, connection, generation) {
  if (!room.state) {
    room.state = await loadDocument(room.documentId, connection.credentials)
    room.awareness = new Awareness(room.state.doc)
    room.awareness.setLocalState(null)
    room.awareness.on('update', ({ added, updated, removed }) => {
      const ids = [...added, ...updated, ...removed]
      broadcast(room, presenceFrame(room.awareness, ids))
    })
  } else {
    await checkDocument(room.state, connection.credentials)
  }
  if (room.state.generation !== generation) return connection.socket.close(4409, 'Reload document')
  room.connections.add(connection)
  if (connection.permission.writable) send(connection, syncStart(room.state.doc))
  sendPresence(room, connection)
}

async function leave(room, connection) {
  if (!room.connections.delete(connection)) return
  if (connection.awarenessId !== null) {
    removeAwarenessStates(room.awareness, [connection.awarenessId], connection)
  }
  if (connection.permission.writable && !Array.from(room.connections).some((peer) => peer.permission.writable)) {
    await saveSnapshot(room, connection.credentials, true)
  }
}

async function revalidate(room) {
  const peers = Array.from(room.connections)
  await Promise.all(
    peers.map(async (connection) => {
      try {
        const permission = new UserPermission(await authorize(room.documentId, connection.credentials))
        if (permission.userId !== connection.permission.userId || permission.role !== connection.permission.role) {
          connection.socket.close(4403, 'Permission changed')
        }
      } catch (error) {
        connection.socket.close(error.status >= 500 ? 1011 : 4403, 'Access unavailable')
      }
    }),
  )
  const active = peers.find((peer) => peer.socket.readyState === WebSocket.OPEN)
  if (active) await checkDocument(room.state, active.credentials)
}

export class RoomService {
  rooms = new Map()

  constructor() {
    this.timer = setInterval(() => {
      for (const room of this.rooms.values()) {
        if (room.invalid || room.checking || !room.connections.size) continue
        for (const connection of room.connections) {
          if (!connection.alive) connection.socket.terminate()
          else if (connection.socket.readyState === WebSocket.OPEN) {
            connection.alive = false
            connection.socket.ping()
          }
        }
        room.checking = true
        this.enqueue(room, () => revalidate(room)).finally(() => {
          room.checking = false
        })
      }
    }, checkIntervalMs)
  }

  // 同一文档的加载、读写、检查和释放共享一个队列。
  enqueue(room, task) {
    room.pending++
    room.tail = room.tail
      .then(() => (room.invalid ? undefined : task()))
      .catch((error) => invalidate(room, error))
      .finally(() => {
        room.pending--
        if (room.invalid && this.rooms.get(room.documentId) === room) this.rooms.delete(room.documentId)
        if (!room.pending && (room.invalid || !room.connections.size)) {
          if (this.rooms.get(room.documentId) === room) this.rooms.delete(room.documentId)
          room.state?.destroy()
        }
      })
    return room.tail
  }

  connect(socket, { documentId, credentials, generation }, permission) {
    const room = this.rooms.get(documentId) ?? new Room(documentId)
    this.rooms.set(documentId, room)
    const connection = new Connection(socket, credentials, permission)
    socket.on('error', () => socket.terminate())
    socket.on('pong', () => {
      connection.alive = true
    })
    socket.on('close', () => this.enqueue(room, () => leave(room, connection)))
    socket.on('message', (bytes, binary) => {
      if (!binary) return socket.close(4400, 'Binary messages required')
      if (connection.queuedBytes + bytes.length > maxBuffer) return socket.close(1013, 'Queue full')
      connection.queuedBytes += bytes.length
      this.enqueue(room, () => handleMessage(room, connection, bytes)).finally(() => {
        connection.queuedBytes -= bytes.length
      })
    })
    this.enqueue(room, async () => {
      try {
        await join(room, connection, generation)
      } catch (error) {
        socket.close(error.status === 409 ? 4409 : 1011, 'Cannot load document')
        if (error.status === 409) invalidate(room, error)
      }
    }).then(() => {
      if (room.invalid && socket.readyState === WebSocket.OPEN) socket.close(1011, 'Room unavailable')
    })
  }

  async stop() {
    clearInterval(this.timer)
    await Promise.all(Array.from(this.rooms.values(), (room) => room.tail))
  }
}
