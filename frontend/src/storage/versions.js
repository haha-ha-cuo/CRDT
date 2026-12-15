import * as Y from 'yjs'

function decode(data) {
  return Uint8Array.from(atob(data), (byte) => byte.charCodeAt(0))
}

export function versionContent({ version, snapshot, updates }) {
  const doc = new Y.Doc()
  try {
    let seq = snapshot.throughSeq
    if (![1, 2].includes(snapshot.encodingVersion)) throw new Error()
    if (snapshot.snapshot !== null) {
      const apply = snapshot.encodingVersion === 2 ? Y.applyUpdateV2 : Y.applyUpdate
      apply(doc, decode(snapshot.snapshot))
    }
    for (const item of updates) {
      if (item.seq !== ++seq) throw new Error()
      Y.applyUpdate(doc, decode(item.update))
    }
    if (seq !== version.throughSeq || doc.store.pendingStructs || doc.store.pendingDs)
      throw new Error()
    return {
      cells: new Map(doc.getMap('cells')),
      formats: new Map(doc.getMap('formats')),
    }
  } catch {
    throw new Error('无法完整读取此版本，请刷新后重试')
  } finally {
    doc.destroy()
  }
}

export function versionApi(id, request, documentToken, session, signal, reload) {
  const base = `/history/${encodeURIComponent(id)}/versions`
  const get = (path) => request(base + path, 'GET', undefined, documentToken)
  async function write(path, body) {
    await session.flush()
    signal.throwIfAborted()
    try {
      return await request(
        `${base}${path}?generation=${session.generation}`,
        'POST',
        body,
        documentToken,
      )
    } catch (error) {
      if (!signal.aborted && [403, 404, 409].includes(error.status)) reload()
      throw error
    }
  }
  return {
    list: (page) => get(`?page=${page}&pageSize=10`),
    async preview(versionId) {
      const detail = await get('/' + encodeURIComponent(versionId))
      signal.throwIfAborted()
      return versionContent(detail)
    },
    save: (name) => write('', { name }),
    async restore(versionId) {
      const result = await write('/' + encodeURIComponent(versionId) + '/restore')
      if (!signal.aborted) reload()
      return result
    },
  }
}
