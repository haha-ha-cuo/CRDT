import { computed, onMounted, onUnmounted, ref, shallowRef, watch } from 'vue'
import * as Y from 'yjs'
import { openWorkspace } from './workspace.js'
import { newId } from './identity.js'
import { useFiles } from './files.js'

export function useDocuments(user, request) {
  const server = useFiles(user, request)
  const status = ref('connecting')
  const synced = ref(false)
  const loading = ref(true)
  const failed = ref(false)
  const documents = shallowRef([])
  const peers = shallowRef([])
  const cursor = ref('A1')
  const activeId = ref(null)
  const opening = ref(false)
  const openError = ref('')
  const stars = ref([])
  const active = computed(() => documents.value.find((d) => d.id === activeId.value && !d.deleted))
  const online = computed(() => peers.value.filter((p) => p.documentId === activeId.value))
  let workspace
  let disposed = false
  let contents
  let navigation = 0

  function localKey(field) {
    return `gridly.${workspace.storageName}.${user.value.id}.${field}`
  }

  // Keep an unfinished edit private to this tab until the document is authorized again.
  function saveDraft(id, draft) {
    sessionStorage.setItem(localKey(`draft.${id}`), JSON.stringify(draft))
  }

  function takeDraft(id) {
    const key = localKey(`draft.${id}`)
    const draft = sessionStorage.getItem(key)
    if (!draft) return
    sessionStorage.removeItem(key)
    return JSON.parse(draft)
  }

  function loadStars() {
    stars.value = JSON.parse(localStorage.getItem(localKey('stars')) || '[]')
  }

  function star(id) {
    stars.value = stars.value.includes(id)
      ? stars.value.filter((key) => key !== id)
      : [id, ...stars.value]
    localStorage.setItem(localKey('stars'), JSON.stringify(stars.value))
  }

  function refresh() {
    const list = []
    for (const file of server.files.value.values()) {
      const id = file.documentId
      const entry = synced.value ? contents?.get(id) : null
      list.push({
        id,
        entry,
        role: file.role,
        deleted: file.deletedAt,
        title: file.title,
        owner: entry?.get('ownerName') || file.ownerId,
        shared: file.role !== 'owner',
        updated: Math.max(Date.parse(file.updatedAt), entry?.get('updated') || 0),
        cells: entry?.get('cells'),
        formats: entry?.get('formats'),
        versions: entry?.get('versions')?.toArray() || [],
      })
    }
    documents.value = list.sort((a, b) => b.updated - a.updated)
  }

  function navigate(id) {
    const url = new URL(location.href)
    if (id) url.searchParams.set('doc', id)
    else url.searchParams.delete('doc')
    url.hash = ''
    history.pushState(null, '', url)
  }

  async function choose(id, fromHistory = false) {
    const version = ++navigation
    opening.value = false
    openError.value = ''
    if (!fromHistory) navigate(id)
    activeId.value = id
    cursor.value = 'A1'
    if (!id) {
      server.reload()
      return
    }
    if (!/^[a-z0-9-]+$/i.test(id)) {
      openError.value = '文档地址无效'
      return
    }
    opening.value = true
    try {
      await server.detail(id)
    } catch (e) {
      if (version !== navigation) return
      openError.value = e.message
      server.reload()
    } finally {
      if (version === navigation) opening.value = false
    }
  }

  function fromUrl() {
    const id = new URLSearchParams(location.search).get('doc')
    choose(id, true)
  }

  function workbook(data) {
    const entry = new Y.Map()
    entry.set('cells', new Y.Map(data.cells))
    entry.set('formats', new Y.Map(data.formats))
    entry.set('versions', new Y.Array())
    return entry
  }

  async function add(title, data = {}) {
    if (!synced.value) throw new Error('协作服务未连接，暂时无法创建表格')
    const entry = workbook(data)
    entry.set('ownerName', user.value.name)
    const file = await server.create(title)
    contents.set(file.documentId, entry)
    return file.documentId
  }

  function initialize(doc) {
    if (!synced.value || doc.role !== 'owner' || doc.deleted || contents.has(doc.id)) return
    const entry = workbook({})
    entry.set('ownerName', user.value.name)
    contents.set(doc.id, entry)
  }

  function snapshot(doc, name) {
    const versions = doc.entry.get('versions')
    versions.unshift([
      {
        id: newId(),
        name,
        time: Date.now(),
        author: user.value.name,
        cells: Array.from(doc.cells),
        formats: Array.from(doc.formats),
      },
    ])
  }

  function restore(doc, version) {
    workspace.doc.transact(() => {
      snapshot(doc, '恢复前备份')
      for (const key of ['cells', 'formats']) {
        doc[key].clear()
        for (const [address, value] of version[key]) doc[key].set(address, value)
      }
      doc.entry.set('updated', Date.now())
    })
  }

  async function mutate(doc, key, value) {
    try {
      await server.update(doc.id, key, value)
    } catch (e) {
      if ([403, 404, 409].includes(e.status)) server.reload()
      throw e
    }
    if (key === 'purge') {
      contents.delete(doc.id)
      if (stars.value.includes(doc.id)) star(doc.id)
    } else {
      contents.get(doc.id)?.set('metadataRevision', newId())
    }
  }

  function navigateStorage(event) {
    if (event.key === localKey('stars')) loadStars()
  }

  function contentChanged(events, transaction) {
    refresh()
    if (
      !transaction.local &&
      events.some(
        (event) => event.target === contents || event.keysChanged?.has('metadataRevision'),
      )
    )
      server.reload()
  }

  onMounted(async () => {
    try {
      workspace = openWorkspace({
        onConnectionStatus: (value) => (status.value = value),
        onSynced: (value) => (synced.value = value),
        onPeers: (value) => (peers.value = value),
      })
      contents = workspace.doc.getMap('fileContents')
      await workspace.ready
      if (disposed) return
      loadStars()
      fromUrl()
      contents.observeDeep(contentChanged)
      window.addEventListener('popstate', fromUrl)
      window.addEventListener('storage', navigateStorage)
      window.addEventListener('focus', server.reload)
    } catch {
      failed.value = true
    } finally {
      loading.value = false
    }
  })

  watch(server.files, refresh)
  watch(synced, (connected) => {
    refresh()
    if (connected && !loading.value) choose(activeId.value, true)
  })
  watch(
    [() => synced.value && !opening.value && !openError.value && active.value?.id, cursor, user],
    ([documentId, cell, account]) => {
      workspace?.setPresence(documentId ? { documentId, cell, name: account.name } : {})
    },
  )
  onUnmounted(() => {
    disposed = true
    navigation++
    server.reset()
    window.removeEventListener('focus', server.reload)
    window.removeEventListener('popstate', fromUrl)
    window.removeEventListener('storage', navigateStorage)
    contents?.unobserveDeep(contentChanged)
    workspace?.close()
  })
  return {
    documents,
    status,
    synced,
    cursor,
    online,
    activeId,
    active,
    opening,
    openError,
    fileLoading: server.loading,
    fileError: server.error,
    reload: server.reload,
    initialize,
    saveDraft,
    takeDraft,
    stars,
    loading,
    failed,
    star,
    choose,
    add,
    snapshot,
    restore,
    mutate,
  }
}
