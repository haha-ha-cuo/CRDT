import { ServiceError } from '../../common/errors.js'
import { DocumentSnapshot } from '../model/DocumentSnapshot.js'

export function readSnapshot({ generation, throughSeq, encodingVersion, snapshot }) {
  if (!Number.isSafeInteger(generation) || generation < 0 || !Number.isSafeInteger(throughSeq)
    || throughSeq < generation || ![1, 2].includes(encodingVersion)) {
    throw new ServiceError(502, 'Unsupported snapshot')
  }
  return new DocumentSnapshot(generation, throughSeq, encodingVersion, snapshot === null ? null : decode(snapshot))
}

export function decode(value) {
  const bytes = Buffer.from(value, 'base64')
  if (!bytes.length || bytes.toString('base64') !== value) throw new ServiceError(502, 'Invalid history data')
  return new Uint8Array(bytes)
}

export function writeSnapshot({ generation, throughSeq, encodingVersion, bytes }) {
  return { generation, throughSeq, encodingVersion, snapshot: Buffer.from(bytes).toString('base64') }
}

export function writeUpdate({ updateId, userId, generation, bytes }) {
  return { updateId, userId, generation, update: Buffer.from(bytes).toString('base64') }
}
