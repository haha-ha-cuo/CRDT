export function validAccount(id) {
  return /^[\p{L}\p{N}_.@-]{2,64}$/u.test(id)
}
