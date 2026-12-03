import { IndexeddbPersistence } from 'y-indexeddb'
import { WebsocketProvider } from 'y-websocket'
import * as Y from 'yjs'

const workspaceName = 'crdt-spreadsheet-workspace-v1'

export function openWorkspace({ onConnectionStatus = () => {} } = {}) {
  const serverUrl = import.meta.env.VITE_YJS_WEBSOCKET_URL?.trim()
  const room = import.meta.env.VITE_YJS_ROOM?.trim() || workspaceName
  const storageName = serverUrl
    ? `${workspaceName}:${JSON.stringify([serverUrl, room])}`
    : workspaceName
  const doc = new Y.Doc()
  const persistence = new IndexeddbPersistence(storageName, doc)
  const channel = typeof BroadcastChannel === 'undefined' ? null : new BroadcastChannel(storageName)
  const provider = serverUrl
    ? new WebsocketProvider(serverUrl, room, doc, { disableBc: true, connect: false })
    : null

  function updateConnectionStatus({ status }) {
    onConnectionStatus(status)
  }

  onConnectionStatus(provider ? 'connecting' : 'local')
  provider?.on('status', updateConnectionStatus)
  provider?.connect()

  function broadcast(update, origin) {
    if (origin !== channel && origin !== persistence) {
      channel?.postMessage({ update })
    }
  }

  if (channel) {
    channel.onmessage = ({ data }) => {
      if (data.vector instanceof Uint8Array) {
        channel.postMessage({ update: Y.encodeStateAsUpdate(doc, data.vector) })
      } else if (data.update instanceof Uint8Array) {
        Y.applyUpdate(doc, data.update, channel)
      }
    }
    doc.on('update', broadcast)
  }

  let timeout
  const storageTimeout = new Promise((_, reject) => {
    timeout = setTimeout(() => reject(new Error('IndexedDB unavailable')), 8000)
  })
  const ready = Promise.race([persistence.whenSynced, storageTimeout])
    .then(() => {
      channel?.postMessage({ vector: Y.encodeStateVector(doc) })
    })
    .finally(() => clearTimeout(timeout))

  return {
    doc,
    ready,
    close() {
      clearTimeout(timeout)
      provider?.off('status', updateConnectionStatus)
      provider?.destroy()
      channel?.close()
      doc.off('update', broadcast)
      doc.destroy()
    },
  }
}
