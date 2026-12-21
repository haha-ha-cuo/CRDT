import { computed, onMounted, onUnmounted, ref, shallowRef, watch } from 'vue'
import { collaborationAvailable, openWorkspace } from './workspace.js'
import { versionApi } from './versions.js'
import { resolveGrant } from './sharing.js'
import { useFiles } from './files.js'

function documentInfo(file) {
  return {
    id: file.documentId,
    role: file.role,
    deleted: file.deletedAt,
    title: file.title,
    owner: file.ownerNickname,
    shared: file.role !== 'owner',
    updated: Date.parse(file.updatedAt),
  }
}

function content(doc) {
  return {
    entry: doc,
    cells: doc.getMap('cells'),
    formats: doc.getMap('formats'),
  }
}

export function useDocuments(user, request) {
  const server = useFiles(user, request)
  const userId = user.value.userId
  const guest = user.value.guest
  const prefix = `gridly.${userId}.`
  const available = ref(false)
  const room = shallowRef(null)
  const synced = computed(() => !!room.value)
  const online = shallowRef([])
  const cursor = ref('A1')
  const activeId = ref(null)
  const opening = ref(false)
  const openError = ref('')
  const stars = ref([])
  const documents = computed(() => Array.from(server.files.value.values(), documentInfo))
  const activeFile = shallowRef(null)
  const status = computed(() => {
    if (opening.value) return 'connecting'
    return (activeId.value ? synced.value : available.value) ? 'connected' : 'disconnected'
  })
  const active = computed(() => {
    const file = activeFile.value
    if (!file || !room.value) return file
    return {
      ...file,
      ...content(room.value.doc),
      role: room.value.role,
      versions: room.value.versions,
    }
  })
  let controller
  let retry
  let poll
  let checking = false
  let disposed = false
  let documentToken
  let draftKey
  const pendingSeeds = new Map()
  const lifetime = new AbortController()

  function saveDraft(id, draft) {
    if (id === activeId.value && draftKey) sessionStorage.setItem(draftKey, JSON.stringify(draft))
  }

  function takeDraft(id) {
    if (id !== activeId.value || !draftKey) return
    const draft = sessionStorage.getItem(draftKey)
    if (!draft) return
    sessionStorage.removeItem(draftKey)
    return JSON.parse(draft)
  }

  function loadStars() {
    stars.value = JSON.parse(localStorage.getItem(prefix + 'stars') || '[]')
  }

  function star(id) {
    stars.value = stars.value.includes(id)
      ? stars.value.filter((key) => key !== id)
      : [id, ...stars.value]
    localStorage.setItem(prefix + 'stars', JSON.stringify(stars.value))
  }

  function navigate(id) {
    const url = new URL(location.href)
    if (id) url.searchParams.set('doc', id)
    else url.searchParams.delete('doc')
    url.hash = ''
    history.pushState(null, '', url)
  }

  function leave() {
    clearTimeout(retry)
    room.value = null
    activeFile.value = null
    documentToken = null
    controller?.abort()
    controller = null
    online.value = []
    draftKey = null
  }

  function disconnected(id, error) {
    const viaShare = !!documentToken
    leave()
    opening.value = false
    if (error.status === 4403) {
      choose(id, true)
      return
    }
    if ([400, 401, 403, 404, 4400].includes(error.status)) {
      if (viaShare && error.status === 403) {
        openError.value = '分享访问已失效，请重新打开原分享链接或联系文档所有者'
      } else {
        openError.value = error.status === 4400 ? '文档同步失败，请重新打开' : error.message
      }
      if (!guest) server.reload()
      return
    }
    openError.value =
      error.status === 4409
        ? '文档版本已更新，正在重新加载…'
        : '协作服务已断开，正在重新验证权限并连接…'
    retry = setTimeout(() => choose(id, true), error.status === 4409 ? 250 : 2500)
  }

  function seed(session, id) {
    const key = prefix + 'new.' + id
    const data = pendingSeeds.get(id) || JSON.parse(sessionStorage.getItem(key))
    if (!data) return
    pendingSeeds.delete(id)
    sessionStorage.removeItem(key)
    if (session.role !== 'owner' || session.generation !== 0) return
    const doc = session.doc
    const values = doc.getMap('cells')
    const styles = doc.getMap('formats')
    if (values.size || styles.size) return
    doc.transact(() => {
      for (const [address, value] of data.cells) values.set(address, value)
      for (const [address, value] of data.formats) styles.set(address, value)
    })
  }

  async function choose(id, fromHistory = false) {
    if (disposed) return
    leave()
    if (!fromHistory) navigate(id)
    activeId.value = id
    cursor.value = 'A1'
    opening.value = false
    openError.value = ''
    if (!id) {
      refresh()
      return
    }
    if (!/^[a-z0-9-]+$/i.test(id)) {
      openError.value = '文档地址无效'
      return
    }
    controller = new AbortController()
    const { signal } = controller
    opening.value = true
    try {
      const grant = await resolveGrant(id, userId, request, signal)
      if (signal.aborted) return
      documentToken = grant
      const file = await server.detail(id, grant)
      if (signal.aborted) return
      const session = await openWorkspace(id, userId, signal, {
        guest,
        documentToken: grant,
        onClose: (error) => disconnected(id, error),
        onPeers: (peers) => {
          online.value = peers
        },
      })
      if (signal.aborted) return
      activeFile.value = documentInfo(file)
      seed(session, id)
      if (!guest)
        session.versions = versionApi(id, request, grant, session, signal, () => choose(id, true))
      draftKey = 'draft.' + session.cacheKey
      room.value = session
      available.value = true
    } catch (error) {
      if (!signal.aborted) disconnected(id, error)
    } finally {
      if (!signal.aborted) opening.value = false
    }
  }

  function fromUrl() {
    choose(new URLSearchParams(location.search).get('doc'), true)
  }

  async function add(title, data = {}) {
    if (!(await collaborationAvailable())) {
      available.value = false
      throw new Error('协作服务未连接，暂时无法创建表格')
    }
    if (disposed) throw new Error('登录状态已变化')
    const cells = Array.from(data.cells ?? [])
    const formats = Array.from(data.formats ?? [])
    const file = await server.create(title)
    if (cells.length || formats.length) {
      // Keep template/import data until the newly allocated room is authenticated and synced.
      try {
        sessionStorage.setItem(
          prefix + 'new.' + file.documentId,
          JSON.stringify({ cells, formats }),
        )
      } catch {
        pendingSeeds.set(file.documentId, { cells, formats })
      }
    }
    return file.documentId
  }

  async function readContent(file) {
    if (file.entry) return file
    const session = await openWorkspace(file.id, userId, lifetime.signal)
    try {
      const { cells, formats } = content(session.doc)
      return { ...file, cells: new Map(cells), formats: new Map(formats) }
    } finally {
      session.close()
    }
  }

  async function mutate(doc, key, value) {
    try {
      const file = await server.update(doc.id, key, value)
      if (key === 'title' && doc.id === activeId.value) activeFile.value = documentInfo(file)
    } catch (e) {
      if ([403, 404, 409].includes(e.status)) server.reload()
      throw e
    }
    if (key === 'purge') {
      pendingSeeds.delete(doc.id)
      sessionStorage.removeItem(prefix + 'new.' + doc.id)
      if (stars.value.includes(doc.id)) star(doc.id)
    }
  }

  async function refresh() {
    if (disposed) return
    const id = activeId.value
    if (id) {
      const session = room.value
      if (!session) return
      try {
        const file = await server.detail(id, documentToken)
        if (room.value !== session) return
        if (file.role !== session.role) return choose(id, true)
        activeFile.value = documentInfo(file)
      } catch (error) {
        if (room.value === session) disconnected(id, error)
      }
      return
    }
    if (guest) return
    if (!server.loading.value) server.reload()
    if (checking) return
    checking = true
    const reachable = await collaborationAvailable()
    if (!activeId.value) available.value = reachable
    checking = false
  }

  function navigateStorage(event) {
    if (event.key === prefix + 'stars') loadStars()
  }

  onMounted(() => {
    loadStars()
    fromUrl()
    window.addEventListener('popstate', fromUrl)
    window.addEventListener('storage', navigateStorage)
    window.addEventListener('focus', refresh)
    poll = setInterval(refresh, 8000)
  })
  watch([room, cursor, user], ([session, cell, account]) => {
    session?.setPresence({ cell, name: account.name })
  })
  onUnmounted(() => {
    disposed = true
    clearInterval(poll)
    lifetime.abort()
    leave()
    server.reset()
    window.removeEventListener('focus', refresh)
    window.removeEventListener('popstate', fromUrl)
    window.removeEventListener('storage', navigateStorage)
  })
  return {
    documents,
    status,
    synced,
    available,
    cursor,
    online,
    activeId,
    active,
    opening,
    openError,
    fileLoading: server.loading,
    fileError: server.error,
    reload: refresh,
    saveDraft,
    takeDraft,
    stars,
    star,
    choose,
    add,
    readContent,
    mutate,
  }
}
