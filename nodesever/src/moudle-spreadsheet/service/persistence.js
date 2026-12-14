import { randomUUID } from 'node:crypto'
import * as Y from 'yjs'
import { authorize } from '../../client/admin.js'
import { historyClient } from '../../client/history.js'
import { ServiceError } from '../../common/errors.js'
import { snapshotInterval } from '../../config/server.js'
import { decode, readSnapshot, writeSnapshot, writeUpdate } from '../convert/history.js'
import { DocumentSnapshot } from '../model/DocumentSnapshot.js'
import { DocumentState } from '../model/DocumentState.js'
import { DocumentUpdate } from '../model/DocumentUpdate.js'

export async function documentState(documentId, credentials) {
  const { userId, role } = await authorize(documentId, credentials)
  const { generation } = await historyClient(documentId, credentials).latest()
  return { documentId, userId, role, generation }
}

export async function loadDocument(documentId, credentials) {
  const client = historyClient(documentId, credentials)
  const snapshot = readSnapshot(await client.latest())
  const state = new DocumentState(documentId, snapshot)
  try {
    if (snapshot.bytes) {
      const apply = snapshot.encodingVersion === 2 ? Y.applyUpdateV2 : Y.applyUpdate
      apply(state.doc, snapshot.bytes)
    }
    for (;;) {
      const batch = await client.updates(state.seq)
      if (batch.generation !== state.generation) throw new ServiceError(409, 'Document restored')
      for (const item of batch.items) {
        if (item.seq !== state.seq + 1) throw new ServiceError(502, 'Non-contiguous history')
        Y.applyUpdate(state.doc, decode(item.update))
        state.seq = item.seq
      }
      if (state.seq === batch.latestSeq) return state
      if (!batch.items.length || state.seq > batch.latestSeq) throw new ServiceError(502, 'Incomplete history')
    }
  } catch (error) {
    state.destroy()
    throw error
  }
}

export async function checkDocument(state, credentials) {
  const batch = await historyClient(state.documentId, credentials).updates(state.seq)
  if (batch.generation !== state.generation || batch.latestSeq !== state.seq) {
    throw new ServiceError(409, 'Document changed outside this room')
  }
}

// 先在私有副本验证增量，提交后才允许其他连接读取。
function previewUpdate(state, bytes) {
  if (!state.preview) {
    state.preview = new Y.Doc()
    Y.applyUpdate(state.preview, Y.encodeStateAsUpdate(state.doc))
  }
  let changed = false
  const markChanged = () => { changed = true }
  const preview = state.preview
  preview.on('update', markChanged)
  try {
    Y.applyUpdate(preview, bytes)
    return changed || Boolean(preview.store.pendingStructs || preview.store.pendingDs)
  } catch {
    throw new ServiceError(400, 'Invalid Yjs update')
  } finally {
    preview.off('update', markChanged)
  }
}

export async function commitUpdate(state, credentials, userId, bytes) {
  try {
    if (!previewUpdate(state, bytes)) return false
    const update = new DocumentUpdate(randomUUID(), userId, state.generation, bytes)
    const client = historyClient(state.documentId, credentials)
    const { seq } = await client.append(writeUpdate(update))
    if (seq !== state.seq + 1) throw new ServiceError(409, 'Document sequence changed')
    Y.applyUpdate(state.doc, bytes)
    state.seq = seq
    return true
  } catch (error) {
    state.preview?.destroy()
    state.preview = null
    throw error
  }
}

export async function checkpoint(state, credentials, force = false) {
  const pending = state.seq - state.snapshotSeq
  if (!pending || (!force && pending < snapshotInterval)) return
  const snapshot = new DocumentSnapshot(state.generation, state.seq, 1, Y.encodeStateAsUpdate(state.doc))
  const result = await historyClient(state.documentId, credentials).snapshot(writeSnapshot(snapshot))
  if (result.generation !== state.generation || result.throughSeq !== state.seq) {
    throw new ServiceError(409, 'Snapshot no longer current')
  }
  state.snapshotSeq = state.seq
}
