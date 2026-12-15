import { documentIdFromPath } from '../../common/document.js'
import { ServiceError } from '../../common/errors.js'

export function parseRequest(request) {
  const documentId = documentIdFromPath(request.url)
  const url = new URL(request.url, 'http://localhost')
  const protocols = request.headers['sec-websocket-protocol']?.split(',').map((p) => p.trim()) ?? []
  if (protocols.length && !protocols.includes('gridly-v1')) {
    throw new ServiceError(400, 'Unsupported protocol')
  }
  const bearer = protocols.find((p) => p.startsWith('bearer.'))?.slice(7)
  const authorization = request.headers.authorization || (bearer && `Bearer ${bearer}`)
  const documentToken =
    request.headers['x-document-token'] || protocols.find((p) => p.startsWith('document.'))?.slice(9)
  if (!authorization) throw new ServiceError(401, 'User credentials required')
  const generation = Number(url.searchParams.get('generation') ?? 0)
  if (!Number.isSafeInteger(generation) || generation < 0) throw new ServiceError(400, 'Invalid generation')
  const expectedRole = url.searchParams.get('role')
  return { documentId, credentials: { authorization, documentToken }, generation, expectedRole }
}
