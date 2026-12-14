export function historyPaths(documentId) {
  const base = `/api/history/internal/${encodeURIComponent(documentId)}`
  return {
    latestSnapshot: `${base}/snapshots/latest`,
    snapshots: `${base}/snapshots`,
    updates: `${base}/updates`,
    updatesAfter: (seq) => `${base}/updates?afterSeq=${encodeURIComponent(seq)}`,
  }
}
