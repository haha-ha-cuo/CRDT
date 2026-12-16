import { onMounted, onUnmounted, ref, shallowRef } from 'vue'
import { clearGrants } from './sharing.js'
import { validAccount } from './identity.js'

const tokenKey = 'gridly.accessToken'

export function accessToken() {
  return localStorage.getItem(tokenKey)
}

async function request(path, method, body, token, documentToken) {
  const service = path.startsWith('/user')
    ? '账号'
    : path.startsWith('/admin')
      ? '分享'
      : path.startsWith('/history')
        ? '版本'
        : '文档'
  const headers = {}
  if (body) headers['Content-Type'] = 'application/json'
  if (token) headers.Authorization = `Bearer ${token}`

  if (documentToken) headers['X-Document-Token'] = documentToken

  let response
  let result
  try {
    response = await fetch(`/api${path}`, {
      method,
      headers,
      body: JSON.stringify(body),
      signal: AbortSignal.timeout(10000),
      cache: 'no-store',
    })
    result = await response.json()
  } catch {
    throw new Error(`无法连接${service}服务，请稍后重试`)
  }
  if (!response.ok || result?.code !== 0) {
    const error = new Error(result?.message || `${service}服务异常，请稍后重试`)
    error.status = response.status
    throw error
  }
  return result.data
}

function checkPassword(password) {
  if (password.length < 8 || password.length > 256) throw new Error('密码长度应为 8–256 位')
}

export function useAccount(warn) {
  const user = shallowRef(null)
  const unavailable = ref(false)
  const ready = ref(false)
  const checking = ref(false)
  let generation = 0
  let timer
  const legacyToken = sessionStorage.getItem(tokenKey)
  if (legacyToken) {
    if (!accessToken()) localStorage.setItem(tokenKey, legacyToken)
    sessionStorage.removeItem(tokenKey)
  }
  let sessionToken = accessToken()

  function setProfile({ userId, account, nickname }) {
    if (user.value?.userId !== userId || user.value.name !== nickname) {
      user.value = { id: `user:${userId}`, userId, account, name: nickname }
    }
    unavailable.value = false
  }

  function disconnect() {
    generation++
    user.value = null
    unavailable.value = true
  }

  function resetSession(token) {
    generation++
    clearGrants()
    sessionToken = token
    user.value = null
    unavailable.value = false
  }

  function clearSession() {
    if (accessToken() === sessionToken) localStorage.removeItem(tokenKey)
    resetSession(null)
  }

  function syncSession(event) {
    if (event.key !== tokenKey && event.key !== null) return
    const token = accessToken()
    if (token === sessionToken) return
    resetSession(token)
    ready.value = !token
    if (token) check()
  }

  async function call(path, method, body, token, documentToken) {
    const version = generation
    try {
      const data = await request(path, method, body, token, documentToken)
      if (version !== generation) throw new Error('登录状态已变化')
      return data
    } catch (error) {
      if (version === generation) {
        if (token && error.status === 401) {
          clearSession()
          warn('登录已失效，请重新登录')
        } else if (!error.status || error.status >= 500) {
          disconnect()
        }
      }
      throw error
    }
  }

  function authenticated(path, method, body, documentToken) {
    if (!sessionToken || sessionToken !== accessToken() || !user.value)
      throw new Error('请重新登录')
    return call(path, method, body, sessionToken, documentToken)
  }

  async function check() {
    if (checking.value) return
    checking.value = true
    const version = generation
    const token = sessionToken
    try {
      const profile = await call('/user/me', 'GET', undefined, token)
      if (version === generation && token) setProfile(profile)
    } catch (error) {
      if (version !== generation) return
      // An anonymous request reaches Spring and returns the expected login challenge.
      if (error.status === 401) {
        user.value = null
        unavailable.value = false
      } else disconnect()
    } finally {
      checking.value = false
      if (sessionToken && sessionToken !== token && !user.value) check()
      else ready.value = true
    }
  }

  onMounted(() => {
    check()
    timer = setInterval(check, 8000)
    window.addEventListener('online', check)
    window.addEventListener('focus', check)
    window.addEventListener('offline', disconnect)
    window.addEventListener('storage', syncSession)
  })
  onUnmounted(() => {
    generation++
    clearInterval(timer)
    window.removeEventListener('online', check)
    window.removeEventListener('focus', check)
    window.removeEventListener('offline', disconnect)
    window.removeEventListener('storage', syncSession)
  })

  async function submit(mode, fields) {
    const { password, newPassword } = fields
    const nickname = fields.name.trim()
    if (mode === 'profile') {
      if (!nickname) throw new Error('请输入昵称')
      setProfile(await authenticated('/user/me', 'PATCH', { nickname }))
      return
    }
    if (mode === 'password') {
      checkPassword(password)
      checkPassword(newPassword)
      await authenticated('/user/me/password', 'PUT', { currentPassword: password, newPassword })
      clearSession()
      return
    }

    const account = fields.id.trim().toLowerCase()
    if (!validAccount(account)) throw new Error('账号须为 2–64 位，可用字母、数字和 _ . @ -')
    checkPassword(password)
    if (mode === 'register') {
      return call('/user/register', 'POST', { account, password, nickname })
    }
    const data = await call('/user/login', 'POST', { account, password })
    localStorage.setItem(tokenKey, data.accessToken)
    resetSession(data.accessToken)
    setProfile(data.user)
  }

  async function logout() {
    const token = sessionToken
    try {
      await authenticated('/user/logout', 'POST')
    } catch (error) {
      if (error.status !== 401) warn('已在本浏览器退出，服务器未确认注销')
    } finally {
      if (sessionToken === token) clearSession()
    }
  }

  return { user, ready, unavailable, checking, check, submit, logout, authenticated }
}
