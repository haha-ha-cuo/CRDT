import { IndexeddbPersistence } from 'y-indexeddb'
import { WebsocketProvider } from 'y-websocket'
import { Awareness, applyAwarenessUpdate, encodeAwarenessUpdate } from 'y-protocols/awareness'
import * as Y from 'yjs'

const workspaceName = 'crdt-spreadsheet-workspace-v1'

export function openWorkspace({ onConnectionStatus, onPeers }) {
  const serverUrl = import.meta.env.VITE_YJS_WEBSOCKET_URL?.trim()
  const room = import.meta.env.VITE_YJS_ROOM?.trim() || workspaceName
  const storageName = serverUrl
    ? `${workspaceName}:${JSON.stringify([serverUrl, room])}`
    : workspaceName
  const doc = new Y.Doc()
  const awareness = new Awareness(doc)
  const persistence = new IndexeddbPersistence(storageName, doc)
  const channel = typeof BroadcastChannel === 'undefined' ? null : new BroadcastChannel(storageName)
  const provider = serverUrl
    ? new WebsocketProvider(serverUrl, room, doc, { awareness, disableBc: true, connect: false })
    : null

  function updateConnectionStatus({ status }) {
    onConnectionStatus(status)
  }

  onConnectionStatus(provider ? 'connecting' : 'local')
  provider?.on('status', updateConnectionStatus)
  provider?.connect()

  awareness.on('change', () => {
    onPeers(
      Array.from(awareness.getStates(), ([id, state]) => ({ id, ...state })).filter(
        (peer) => peer.id !== doc.clientID && peer.documentId,
      ),
    )
  })

  function announce() {
    channel?.postMessage({ presence: encodeAwarenessUpdate(awareness, [doc.clientID]) })
  }
  awareness.on('update', (_, origin) => {
    if (origin === 'local') announce()
  })

  function broadcast(update, origin) {
    if (origin !== channel && origin !== persistence) {
      channel?.postMessage({ update })
    }
  }

  if (channel) {
    channel.onmessage = ({ data }) => {
      if (data.vector instanceof Uint8Array) {
        channel.postMessage({ update: Y.encodeStateAsUpdate(doc, data.vector) })
        announce()
      } else if (data.presence instanceof Uint8Array) {
        applyAwarenessUpdate(awareness, data.presence, channel)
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
    storageName,
    remote: Boolean(provider),
    setPresence: (state) => awareness.setLocalState(state),
    close() {
      awareness.setLocalState(null)
      clearTimeout(timeout)
      provider?.off('status', updateConnectionStatus)
      provider?.destroy()
      channel?.close()
      doc.off('update', broadcast)
      doc.destroy()
    },
  }
}
