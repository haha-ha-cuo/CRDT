import { shallowRef } from 'vue'
import { newId, validAccount } from './identity.js'

const tokenKey = 'gridly.accessToken'

async function request(path, method, body, token) {
  const headers = {}
  if (body) headers['Content-Type'] = 'application/json'
  if (token) headers.Authorization = `Bearer ${token}`

  let response
  let result
  try {
    response = await fetch(`/api/user${path}`, {
      method,
      headers,
      body: JSON.stringify(body),
      signal: AbortSignal.timeout(10000),
      cache: 'no-store',
    })
    result = await response.json()
  } catch {
    throw new Error('无法连接账号服务，请稍后重试')
  }
  if (!response.ok || result.code !== 0) {
    const error = new Error(result.message || '账号服务异常，请稍后重试')
    error.status = response.status
    throw error
  }
  return result.data
}

function checkPassword(password) {
  if (password.length < 8 || password.length > 256) throw new Error('密码长度应为 8–256 位')
}

export function useAccount(warn) {
  const user = shallowRef()
  let guest

  function setProfile({ userId, account, nickname }) {
    user.value = { id: `user:${userId}`, userId, account, name: nickname }
  }

  function clearSession() {
    sessionStorage.removeItem(tokenKey)
    user.value = guest
  }

  async function authenticated(path, method, body) {
    try {
      return await request(path, method, body, sessionStorage.getItem(tokenKey))
    } catch (error) {
      if (error.status === 401) {
        clearSession()
        warn('登录已失效，请重新登录')
      }
      throw error
    }
  }

  async function restoreSession() {
    try {
      let id = localStorage.getItem('gridly.guest')
      if (!id) {
        id = `guest:${newId()}`
        localStorage.setItem('gridly.guest', id)
      }
      guest = { id, name: '访客', guest: true }
      user.value = guest
      if (!sessionStorage.getItem(tokenKey)) return
    } catch {
      user.value = { unavailable: true }
      return
    }
    try {
      setProfile(await authenticated('/me', 'GET'))
    } catch (error) {
      if (error.status !== 401) warn('暂时无法验证登录，当前为访客。请稍后刷新重试')
    }
  }

  async function submit(mode, fields) {
    const { password, newPassword } = fields
    const nickname = fields.name.trim()
    if (mode === 'profile') {
      if (!nickname) throw new Error('请输入昵称')
      setProfile(await authenticated('/me', 'PATCH', { nickname }))
      return
    }
    if (mode === 'password') {
      checkPassword(password)
      checkPassword(newPassword)
      await authenticated('/me/password', 'PUT', { currentPassword: password, newPassword })
      clearSession()
      return
    }

    const account = fields.id.trim().toLowerCase()
    if (!validAccount(account)) throw new Error('账号须为 2–64 位，可用字母、数字和 _ . @ -')
    checkPassword(password)
    if (mode === 'register') {
      return request('/register', 'POST', { account, password, nickname })
    }
    const data = await request('/login', 'POST', { account, password })
    sessionStorage.setItem(tokenKey, data.accessToken)
    setProfile(data.user)
  }

  async function logout() {
    try {
      await authenticated('/logout', 'POST')
    } catch (error) {
      if (error.status !== 401) warn('已在本页退出，服务器未确认注销')
    } finally {
      clearSession()
    }
  }

  return { user, restoreSession, submit, logout }
}
