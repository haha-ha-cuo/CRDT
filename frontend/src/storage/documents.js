import { computed, onMounted, onUnmounted, ref, shallowRef, watch } from 'vue'
import * as Y from 'yjs'
import { templateData, templates } from '../spreadsheet/templates.js'
import { openWorkspace } from './workspace.js'
import { newId } from './identity.js'

const samples = [
  ['project', '产品迭代计划', 0, true],
  ['budget', '月度收支明细', 1, true],
  ['content', '内容运营排期', 2, false],
  ['sales', '季度销售数据汇总', 3, false],
  ['team', '团队通讯录', 5, true],
  ['budget', '年度活动预算', 7, false],
]

export function useDocuments(user) {
  const status = ref('local')
  const loading = ref(true)
  const failed = ref(false)
  const documents = shallowRef([])
  const peers = shallowRef([])
  const cursor = ref('A1')
  const activeId = ref(null)
  const stars = ref([])
  const active = computed(() => documents.value.find((d) => d.id === activeId.value && !d.deleted))
  const online = computed(() => peers.value.filter((p) => p.documentId === activeId.value))
  let workspace
  let catalog

  function localKey(field) {
    return `gridly.${workspace.storageName}.${user.value.id}.${field}`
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

  function access(entry, id) {
    const owner = entry.get('owner')
    if (!owner || owner === user.value.id) return 'owner'
    const direct = user.value.account && entry.get('members')?.get(user.value.account)
    if (direct) return direct
    const link = entry.get('link')
    if (link && link.token === localStorage.getItem(localKey(id))) return link.role
    return entry.get('roomRole')
  }

  function refresh() {
    const list = []
    for (const [id, entry] of catalog) {
      const role = access(entry, id)
      const deleted = entry.get('deleted')
      if (!role || (deleted && role !== 'owner')) continue
      const members = entry.get('members')
      const link = entry.get('link')
      const roomRole = entry.get('roomRole')
      list.push({
        id,
        entry,
        role,
        deleted,
        link,
        roomRole,
        members,
        shared: Boolean(members?.size || link || roomRole),
        title: entry.get('title'),
        owner: entry.get('ownerName') || '我',
        updated: entry.get('updated') || entry.get('createdAt'),
        cells: entry.get('cells'),
        formats: entry.get('formats'),
        versions: entry.get('versions')?.toArray() || [],
      })
    }
    documents.value = list.sort((a, b) => b.updated - a.updated)
  }

  function choose(id) {
    cursor.value = 'A1'
    activeId.value = id
    const url = new URL(location.href)
    if (id) url.searchParams.set('doc', id)
    else url.searchParams.delete('doc')
    url.hash = ''
    history.pushState(null, '', url)
  }

  function fromUrl() {
    cursor.value = 'A1'
    const id = new URLSearchParams(location.search).get('doc')
    const token = new URLSearchParams(location.hash.slice(1)).get('share')
    if (id && token) localStorage.setItem(localKey(id), token)
    activeId.value = id
    refresh()
  }

  function add(title, data = {}, time = Date.now()) {
    const id = newId()
    const entry = new Y.Map()
    entry.set('title', title)
    entry.set('createdAt', time)
    entry.set('owner', user.value.id)
    entry.set('ownerName', user.value.name)
    if (workspace.remote && user.value.guest) entry.set('roomRole', 'edit')
    entry.set('cells', new Y.Map(data.cells))
    entry.set('formats', new Y.Map(data.formats))
    entry.set('members', new Y.Map())
    entry.set('versions', new Y.Array())
    catalog.set(id, entry)
    return id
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

  function mutate(doc, key, value) {
    if (access(doc.entry, doc.id) !== 'owner') return
    workspace.doc.transact(() => {
      if (!doc.entry.has('owner') && ['member', 'link', 'roomRole'].includes(key)) {
        doc.entry.set('owner', user.value.id)
        doc.entry.set('ownerName', user.value.name)
      }
      if (key === 'purge') catalog.delete(doc.id)
      else if (key === 'member') {
        if (value.role) doc.members.set(value.id, value.role)
        else doc.members.delete(value.id)
      } else {
        if (value) doc.entry.set(key, value)
        else doc.entry.delete(key)
        if (key === 'title') doc.entry.set('updated', Date.now())
      }
    })
  }

  function navigateStorage(event) {
    if (event.key === localKey('stars')) loadStars()
  }

  onMounted(async () => {
    if (user.value.unavailable) {
      loading.value = false
      failed.value = true
      return
    }
    try {
      workspace = openWorkspace({
        onConnectionStatus: (value) => (status.value = value),
        onPeers: (value) => (peers.value = value),
      })
      catalog = workspace.doc.getMap('spreadsheets')
      await workspace.ready
      const meta = workspace.doc.getMap('workspace')
      if (!workspace.remote && !meta.get('initialized')) {
        workspace.doc.transact(() => {
          meta.set('initialized', true)
          if (catalog.size || !user.value.guest || location.search.includes('doc=')) return
          for (const [template, title, days, favorite] of samples) {
            const data = templateData(templates.find((t) => t.id === template))
            const id = add(title, data, Date.now() - days * 86400000)
            if (favorite) star(id)
          }
        })
      }
      loadStars()
      fromUrl()
      catalog.observeDeep(refresh)
      window.addEventListener('popstate', fromUrl)
      window.addEventListener('storage', navigateStorage)
    } catch {
      failed.value = true
    } finally {
      loading.value = false
    }
  })

  // Existing workbooks predate styles, members and version history.
  watch(documents, (list) => {
    for (const doc of list) {
      if (!doc.formats) doc.entry.set('formats', new Y.Map())
      if (!doc.members) doc.entry.set('members', new Y.Map())
      if (!doc.entry.has('versions')) doc.entry.set('versions', new Y.Array())
    }
  })
  watch(user, (next, prev) => {
    if (next.id !== prev.id) choose(null)
    loadStars()
    refresh()
  })
  watch([() => active.value?.id, cursor, user], ([documentId, cell, account]) => {
    workspace?.setPresence(documentId ? { documentId, cell, name: account.name } : {})
  })
  onUnmounted(() => {
    window.removeEventListener('popstate', fromUrl)
    window.removeEventListener('storage', navigateStorage)
    catalog?.unobserveDeep(refresh)
    workspace?.close()
  })
  return {
    documents,
    status,
    cursor,
    online,
    activeId,
    active,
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
