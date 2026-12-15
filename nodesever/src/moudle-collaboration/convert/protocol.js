import * as decoding from 'lib0/decoding'
import * as encoding from 'lib0/encoding'
import * as sync from 'y-protocols/sync'
import { encodeAwarenessUpdate, modifyAwarenessUpdate } from 'y-protocols/awareness'
import { ServiceError } from '../../common/errors.js'

function frame(type, write) {
  const encoder = encoding.createEncoder()
  encoding.writeVarUint(encoder, type)
  write(encoder)
  return encoding.toUint8Array(encoder)
}

export const syncStart = (doc) => frame(0, (encoder) => sync.writeSyncStep1(encoder, doc))
export const syncReply = (doc, vector) => frame(0, (encoder) => sync.writeSyncStep2(encoder, doc, vector))
export const updateFrame = (bytes) => frame(0, (encoder) => sync.writeUpdate(encoder, bytes))
export const presenceFrame = (awareness, ids) =>
  frame(1, (encoder) => {
    encoding.writeVarUint8Array(encoder, encodeAwarenessUpdate(awareness, ids))
  })

export function readFrame(bytes) {
  const decoder = decoding.createDecoder(bytes)
  const type = decoding.readVarUint(decoder)
  if (type === 4 && !decoding.hasContent(decoder)) return { kind: 'flush' }
  if (type === 3) return { kind: 'query' }
  let kind
  if (type === 0) {
    const step = decoding.readVarUint(decoder)
    if (step === sync.messageYjsSyncStep1) kind = 'vector'
    if (step === sync.messageYjsSyncStep2 || step === sync.messageYjsUpdate) kind = 'update'
  } else if (type === 1) {
    kind = 'presence'
  }
  if (!kind) throw new ServiceError(400, 'Unknown message')
  const payload = decoding.readVarUint8Array(decoder)
  if (decoding.hasContent(decoder)) throw new ServiceError(400, 'Invalid message')
  return { kind, payload }
}

export function readPresence(bytes, userId, documentId) {
  const decoder = decoding.createDecoder(bytes)
  if (decoding.readVarUint(decoder) !== 1) return null
  const clientId = decoding.readVarUint(decoder)
  const update = modifyAwarenessUpdate(bytes, (state) => (state === null ? null : { ...state, userId, documentId }))
  return { clientId, update }
}
