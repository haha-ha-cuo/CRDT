import { ref, shallowRef } from 'vue'

export function useFiles(user, request) {
  const files = shallowRef(new Map())
  const loading = ref(false)
  const error = ref('')
  let revision = 0

  function reset() {
    revision++
    files.value = new Map()
    error.value = ''
    loading.value = false
  }

  async function list(scope, version) {
    const items = []
    for (let page = 1; version === revision; page++) {
      const result = await request(`/file?scope=${scope}&page=${page}&pageSize=100`, 'GET')
      items.push(...result.items)
      if (!result.items.length || page * result.pageSize >= result.total) break
    }
    return items
  }

  async function reload() {
    if (!user.value.userId) return
    const version = ++revision
    loading.value = true
    try {
      const [active, trash] = await Promise.all([list('all', version), list('trash', version)])
      if (version !== revision) return
      files.value = new Map([...active, ...trash].map((file) => [file.documentId, file]))
      error.value = ''
    } catch (e) {
      if (version === revision) {
        files.value = new Map()
        error.value = e.message
      }
    } finally {
      if (version === revision) loading.value = false
    }
  }

  function remember(id, file) {
    const next = new Map(files.value)
    if (file) next.set(id, file)
    else next.delete(id)
    files.value = next
    if (loading.value || error.value) reload()
  }

  async function create(title) {
    const file = await request('/file', 'POST', { title, type: 'spreadsheet' })
    remember(file.documentId, file)
    return file
  }

  async function detail(id) {
    const file = await request(`/file/${encodeURIComponent(id)}`, 'GET')
    remember(id, file)
    return file
  }

  async function update(id, key, value) {
    const path = `/file/${encodeURIComponent(id)}`
    let file
    if (key === 'title') {
      file = await request(path, 'PATCH', { title: value })
    } else if (key === 'purge') {
      await request(`${path}/permanent`, 'DELETE')
    } else if (key === 'deleted' && value) {
      const current = files.value.get(id)
      await request(path, 'DELETE')
      if (!current) return reload()
      file = { ...current, deletedAt: new Date().toISOString() }
    } else if (key === 'deleted') {
      file = await request(`${path}/restore`, 'POST')
    } else {
      throw new Error('不支持的文档操作')
    }
    remember(id, file)
  }

  return { files, loading, error, reset, reload, create, detail, update }
}
