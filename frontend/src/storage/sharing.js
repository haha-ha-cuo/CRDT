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

export async function resolveGrant(id, userId, request, signal) {
  const token = new URLSearchParams(location.hash.slice(1)).get('share')
  const key = grantPrefix + userId + '.' + id
  if (token !== null) {
    const grant = await request(`/admin/${id}/share-links/redeem`, 'POST', { token })
    signal.throwIfAborted()
    sessionStorage.setItem(key, grant.documentToken)
    history.replaceState({ viaShare: true }, '', documentUrl(id))
    return grant.documentToken
  }
  return history.state?.viaShare ? sessionStorage.getItem(key) : null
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
    links: () => request(links, 'GET'),
    createLink(role, days) {
      const expiresAt = days ? new Date(Date.now() + days * 86400000).toISOString() : null
      return request(links, 'POST', { role, expiresAt })
    },
    changeLink: (linkId, role) => request(links + '/' + linkId, 'PUT', { role }),
    revoke: (linkId) => request(links + '/' + linkId, 'DELETE'),
  }
}
