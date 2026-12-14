import { IndexeddbPersistence } from 'y-indexeddb'
import { WebsocketProvider } from 'y-websocket'
import * as Y from 'yjs'

const workspaceName = 'crdt-spreadsheet-workspace-v1'

export function openWorkspace({ onConnectionStatus, onPeers, onSynced }) {
  const protocol = location.protocol === 'https:' ? 'wss' : 'ws'
  // Node binds localhost, which may resolve to IPv6 even when Vite serves IPv4.
  const host = ['127.0.0.1', '[::1]'].includes(location.hostname) ? 'localhost' : location.hostname
  const serverUrl = import.meta.env.VITE_YJS_WEBSOCKET_URL?.trim() || `${protocol}://${host}:1234`
  const room = import.meta.env.VITE_YJS_ROOM?.trim() || workspaceName
  const storageName = `${workspaceName}:${JSON.stringify([serverUrl, room])}`
  const doc = new Y.Doc()
  const persistence = new IndexeddbPersistence(storageName, doc)
  const provider = new WebsocketProvider(serverUrl, room, doc, { disableBc: true, connect: false })
  const { awareness } = provider

  provider.on('sync', onSynced)
  provider.on('connection-close', () => onConnectionStatus('disconnected'))
  provider.on('status', ({ status }) => {
    if (status !== 'connecting') onConnectionStatus(status)
  })
  awareness.on('change', () => {
    onPeers(
      Array.from(awareness.getStates(), ([id, state]) => ({ id, ...state })).filter(
        (peer) => peer.id !== doc.clientID && peer.documentId,
      ),
    )
  })
  provider.connect()

  let timeout
  const storageTimeout = new Promise((_, reject) => {
    timeout = setTimeout(() => reject(new Error('IndexedDB unavailable')), 8000)
  })
  const ready = Promise.race([persistence.whenSynced, storageTimeout]).finally(() =>
    clearTimeout(timeout),
  )

  return {
    doc,
    ready,
    storageName,
    setPresence: (state) => awareness.setLocalState(state),
    close() {
      awareness.setLocalState(null)
      clearTimeout(timeout)
      provider.off('sync', onSynced)
      provider.destroy()
      doc.destroy()
    },
  }
}
