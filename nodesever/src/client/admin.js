export function authorizePath(documentId) {
  return `/api/admin/internal/${encodeURIComponent(documentId)}/authorize`
}
