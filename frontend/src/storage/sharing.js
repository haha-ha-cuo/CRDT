const grantPrefix = 'gridly.grant.'

export function documentUrl(id, token) {
  const url = new URL(location.pathname, location.origin)
  url.searchParams.set('doc', id)
  if (token) url.hash = new URLSearchParams({ share: token }).toString()
  return url.href
}

export function clearGrants() {
  for (const key of Object.keys(sessionStorage)) {
    if (key.startsWith(grantPrefix)) sessionStorage.removeItem(key)
  }
}

function rememberGrant(id, userId, token, guest = false) {
  sessionStorage.setItem(grantPrefix + userId + '.' + id, token)
  history.replaceState({ viaShare: true, guestId: guest ? userId : null }, '', documentUrl(id))
}

export async function guestProfile(request, signal) {
  const id = new URLSearchParams(location.search).get('doc')
  if (!id || !/^[a-z0-9-]+$/i.test(id)) return null
  const token = new URLSearchParams(location.hash.slice(1)).get('share')
  let userId = history.state?.guestId
  if (token !== null) {
    const grant = await request(`/admin/${id}/share-links/redeem`, 'POST', { token })
    signal.throwIfAborted()
    userId = grant.userId
    rememberGrant(id, userId, grant.documentToken, true)
  }
  if (!userId || !sessionStorage.getItem(grantPrefix + userId + '.' + id)) return null
  return {
    id: userId,
    userId,
    guest: true,
    documentId: id,
    name: '访客 ' + userId.slice(-4).toUpperCase(),
  }
}

export async function resolveGrant(id, userId, request, signal) {
  const token = new URLSearchParams(location.hash.slice(1)).get('share')
  if (token !== null) {
    const grant = await request(`/admin/${id}/share-links/redeem`, 'POST', { token })
    signal.throwIfAborted()
    rememberGrant(id, userId, grant.documentToken)
    return grant.documentToken
  }
  return history.state?.viaShare ? sessionStorage.getItem(grantPrefix + userId + '.' + id) : null
}

export function sharingApi(id, request) {
  const base = `/admin/${encodeURIComponent(id)}`
  const members = base + '/members'
  const links = base + '/share-links'
  return {
    async members() {
      const result = []
      for (let page = 1; ; page++) {
        const data = await request(`${members}?page=${page}&pageSize=100`, 'GET')
        result.push(...data.items)
        if (!data.items.length || result.length >= data.total) return result
      }
    },
    invite: (account, role) => request(members, 'POST', { account, role }),
    change: (userId, role) => request(members + '/' + userId, 'PUT', { role }),
    remove: (userId) => request(members + '/' + userId, 'DELETE'),
    current: () => request(links + '/current', 'GET'),
    configure: (settings) => request(links + '/current', 'PUT', settings),
  }
}
