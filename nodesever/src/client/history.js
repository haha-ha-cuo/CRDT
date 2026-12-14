import { request } from './spring.js'

export function historyPaths(documentId) {
  const base = `/api/history/internal/${encodeURIComponent(documentId)}`
  return {
    latestSnapshot: `${base}/snapshots/latest`,
    snapshots: `${base}/snapshots`,
    updates: `${base}/updates`,
    updatesAfter: (seq) => `${base}/updates?afterSeq=${encodeURIComponent(seq)}`,
  }
}

export function historyClient(documentId, credentials) {
  const paths = historyPaths(documentId)
  return {
    latest: () => request(paths.latestSnapshot, credentials),
    updates: (seq) => request(paths.updatesAfter(seq), credentials),
    append: (data) => request(paths.updates, credentials, 'POST', data),
    snapshot: (data) => request(paths.snapshots, credentials, 'POST', data),
  }
}
