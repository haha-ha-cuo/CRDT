import { shallowRef } from 'vue'
import { newId, validAccount } from './identity.js'

const sessionKey = 'gridly.session'
const accountKey = (id) => `gridly.account.${id}`
const readAccount = (id) => JSON.parse(localStorage.getItem(accountKey(id)))

async function hash(password, salt) {
  if (!crypto.subtle) throw new Error('请通过 HTTPS 或 localhost 登录')
  const encode = new TextEncoder()
  const key = await crypto.subtle.importKey('raw', encode.encode(password), 'PBKDF2', false, [
    'deriveBits',
  ])
  const bits = await crypto.subtle.deriveBits(
    { name: 'PBKDF2', hash: 'SHA-256', salt: encode.encode(salt), iterations: 600000 },
    key,
    256,
  )
  return btoa(String.fromCharCode(...new Uint8Array(bits)))
}

export function useAccount() {
  const user = shallowRef()
  let guestId

  function signIn(account) {
    if (account) {
      sessionStorage.setItem(sessionKey, account.id)
      user.value = { id: account.id, name: account.name }
    } else {
      sessionStorage.removeItem(sessionKey)
      user.value = { id: guestId, name: '访客', guest: true }
    }
  }

  try {
    guestId = localStorage.getItem('gridly.guest')
    if (!guestId) {
      guestId = `guest:${newId()}`
      localStorage.setItem('gridly.guest', guestId)
    }
    const session = sessionStorage.getItem(sessionKey)
    signIn(session && readAccount(session))
  } catch {
    user.value = { unavailable: true }
  }

  async function submit(mode, fields) {
    const id = mode === 'profile' ? user.value.id : fields.id.trim().toLowerCase()
    if (!validAccount(id)) throw new Error('请输入 2–64 位账号')
    const current = readAccount(id)
    if (mode === 'register' && current) throw new Error('账号已注册')
    if (mode === 'login' || (mode === 'profile' && fields.newPassword)) {
      if (!current || current.hash !== (await hash(fields.password, current.salt))) {
        throw new Error('账号或密码错误')
      }
    }
    if (mode === 'login') return signIn(current)
    const next = { ...current, id, name: fields.name.trim() || id }
    if (mode === 'register' || fields.newPassword) {
      const password = mode === 'register' ? fields.password : fields.newPassword
      if (password.length < 8) throw new Error('密码至少 8 位')
      next.salt = newId()
      next.hash = await hash(password, next.salt)
    }
    localStorage.setItem(accountKey(id), JSON.stringify(next))
    signIn(next)
  }

  return { user, submit, logout: () => signIn(null) }
}
