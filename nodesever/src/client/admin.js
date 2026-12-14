import { request } from './spring.js'

export function authorizePath(documentId) {
  return `/api/admin/internal/${encodeURIComponent(documentId)}/authorize`
}

export function authorize(documentId, credentials) {
  return request(authorizePath(documentId), credentials, 'POST')
}
