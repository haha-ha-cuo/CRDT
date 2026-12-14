export function newId() {
  if (crypto.randomUUID) return crypto.randomUUID()
  // LAN workspaces can run on HTTP, where randomUUID is unavailable.
  const bytes = crypto.getRandomValues(new Uint8Array(16))
  return Array.from(bytes, (byte) => byte.toString(16).padStart(2, '0')).join('')
}

export function validAccount(id) {
  return /^[\p{L}\p{N}_.@-]{2,64}$/u.test(id)
}
