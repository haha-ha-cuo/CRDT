import { IndexeddbPersistence } from 'y-indexeddb'
import { WebsocketProvider } from 'y-websocket'
import * as Y from 'yjs'
import { accessToken } from './accounts.js'

const protocol = location.protocol === 'https:' ? 'wss' : 'ws'
const endpoint = `${protocol}://${location.host}/collab/ws`

export async function collaborationAvailable() {
  try {
    const response = await fetch('/collab/health', {
      cache: 'no-store',
      signal: AbortSignal.timeout(3500),
    })
    return response.ok && (await response.text()) === 'okay'
  } catch {
    return false
  }
}

async function documentState(id, userId, token, documentToken, signal) {
  const headers = { Authorization: `Bearer ${token}` }
  if (documentToken) headers['X-Document-Token'] = documentToken
  const response = await fetch(`/collab/documents/${encodeURIComponent(id)}`, {
    headers,
    cache: 'no-store',
    redirect: 'error',
    signal,
  })
  if (!response.ok) {
    const messages = {
      401: '协作身份验证失败，请检查登录状态和服务密钥',
      403: '没有文档访问权限',
      404: '文档不存在或已删除',
    }
    const error = new Error(messages[response.status] || '协作服务暂不可用')
    error.status = response.status
    error.collaboration = true
    throw error
  }
  const state = await response.json()
  if (
    state.documentId !== id ||
    state.userId !== userId ||
    !['owner', 'edit', 'view'].includes(state.role) ||
    !Number.isSafeInteger(state.generation) ||
    state.generation < 0
  )
    throw new Error('文档身份或版本校验失败')
  return state
}

// Only one acknowledgement can be pending per socket. A timeout retires the socket
// so a delayed reply cannot confirm a later save.
function persistenceBarrier(provider) {
  const flushFrame = 4
  let pending
  provider.messageHandlers[flushFrame] = () => pending?.resolve()
  provider.on('connection-close', () => pending?.reject(new Error('协作连接已断开，未确认保存')))
  return async () => {
    if (!provider.synced || provider.ws?.readyState !== WebSocket.OPEN) {
      throw new Error('请等待表格同步后再操作')
    }
    if (pending) throw new Error('正在确认编辑已保存')
    const confirmation = Promise.withResolvers()
    pending = confirmation
    const timer = setTimeout(() => {
      confirmation.reject(new Error('未能确认编辑已保存，请在重连后重试'))
      provider.disconnect()
    }, 15000)
    try {
      provider.ws.send(Uint8Array.of(flushFrame))
      await confirmation.promise
    } finally {
      clearTimeout(timer)
      pending = null
    }
  }
}

export async function openWorkspace(
  id,
  userId,
  signal,
  { guest, documentToken, onClose, onPeers } = {},
) {
  const token = guest ? 'guest' : accessToken()
  if (!token) throw new Error('请重新登录')
  const timeout = AbortSignal.timeout(15000)
  const opening = AbortSignal.any([signal, timeout])
  const { role, generation } = await documentState(id, userId, token, documentToken, opening)
  opening.throwIfAborted()

  const doc = new Y.Doc()
  const cacheKey = JSON.stringify(['gridly:document:v1', endpoint, userId, id, generation])
  let provider
  let closed = false
  function close() {
    if (closed) return
    closed = true
    signal.removeEventListener('abort', close)
    provider?.destroy()
    doc.destroy()
  }
  signal.addEventListener('abort', close, { once: true })

  try {
    // Load pending edits before the first state vector. Readers only see committed server data.
    const persistence = guest || role === 'view' ? null : new IndexeddbPersistence(cacheKey, doc)
    const cancelled = new Promise((_, reject) => {
      opening.addEventListener('abort', () => reject(opening.reason), { once: true })
    })
    if (persistence) await Promise.race([persistence.whenSynced, cancelled])
    opening.throwIfAborted()
    if (!guest && token !== accessToken()) throw new Error('登录状态已变化')

    const protocols = ['gridly-v1', `bearer.${token}`]
    if (documentToken) protocols.push(`document.${documentToken}`)
    provider = new WebsocketProvider(endpoint, id, doc, {
      protocols,
      params: { generation: String(generation), role },
      disableBc: true,
      connect: false,
      // Every new socket must fetch the current role and generation first.
      shouldReconnect: () => false,
    })
    const flush = persistenceBarrier(provider)
    const { awareness } = provider
    awareness.setLocalState(null)
    awareness.on('change', () => {
      if (closed || !onPeers) return
      onPeers(
        Array.from(awareness.getStates(), ([client, state]) => ({ ...state, id: client })).filter(
          (peer) =>
            peer.id !== doc.clientID &&
            peer.documentId === id &&
            typeof peer.cell === 'string' &&
            /^[A-Z][1-9]\d{0,2}$/.test(peer.cell) &&
            typeof peer.name === 'string' &&
            peer.name,
        ),
      )
    })
    const ready = new Promise((resolve, reject) => {
      let synced = false
      provider.on('sync', (value) => {
        if (value) {
          synced = true
          resolve()
        }
      })
      provider.on('connection-close', (event) => {
        if (closed) return
        const error = new Error('协作连接已断开')
        error.status = event?.code
        if (!synced) reject(error)
        else
          queueMicrotask(() => {
            if (!closed) onClose?.(error)
          })
      })
      provider.connect()
    })
    await Promise.race([ready, cancelled])
    opening.throwIfAborted()
    return {
      doc,
      role,
      generation,
      cacheKey,
      flush,
      close,
      setPresence: (state) => awareness.setLocalState(state),
    }
  } catch (error) {
    close()
    throw error
  }
}
