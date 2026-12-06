import {
  clearTokens,
  getAccessToken,
  getRefreshToken,
  saveTokens
} from './auth/tokenStorage.js'

const base = (import.meta.env.VITE_API_BASE || '').replace(/\/+$/, '')
export const AUTH_EXPIRED_EVENT = 'ai-birds:auth-expired'
let refreshInFlight = null

function isAuthRequest(path) {
  return path.startsWith('/api/auth/login')
    || path.startsWith('/api/auth/register')
    || path.startsWith('/api/auth/refresh')
    || path.startsWith('/api/auth/captcha/')
    || path.startsWith('/api/auth/email-code')
}

async function parseResponse(response) {
  const contentType = response.headers.get('content-type') || ''
  const data = contentType.includes('application/json')
    ? await response.json()
    : await response.text()
  if (!response.ok) {
    const error = new Error(data?.message || `请求失败 (${response.status})`)
    error.status = response.status
    error.payload = data
    error.unauthorized = response.status === 401
    throw error
  }
  return data
}

async function refreshAccessToken() {
  if (!refreshInFlight) {
    refreshInFlight = (async () => {
      const refreshToken = getRefreshToken()
      if (!refreshToken) throw new Error('登录状态已失效')
      let response
      try {
        response = await fetch(base + '/api/auth/refresh', {
          method: 'POST',
          headers: {
            Accept: 'application/json',
            'Content-Type': 'application/json'
          },
          body: JSON.stringify({ refreshToken })
        })
      } catch (cause) {
        const error = new Error('无法连接后端，请确认后端已启动。')
        error.network = true
        error.cause = cause
        throw error
      }
      const data = await parseResponse(response)
      saveTokens(data.token.accessToken, data.token.refreshToken)
      return data.token.accessToken
    })().finally(() => {
      refreshInFlight = null
    })
  }
  return refreshInFlight
}

function expireSession() {
  clearTokens()
  window.dispatchEvent(new Event(AUTH_EXPIRED_EVENT))
}

export async function request(path, options = {}, retry = true) {
  const headers = new Headers(options.headers || {})
  headers.set('Accept', 'application/json')
  const isFormData = options.body instanceof FormData
  if (options.body !== undefined && !isFormData) {
    headers.set('Content-Type', 'application/json')
  }
  const accessToken = getAccessToken()
  if (accessToken && !headers.has('Authorization')) {
    headers.set('Authorization', `Bearer ${accessToken}`)
  }

  let response
  try {
    response = await fetch(base + path, {
      ...options,
      headers,
      body: options.body === undefined
        ? undefined
        : isFormData ? options.body : JSON.stringify(options.body)
    })
  } catch (cause) {
    const error = new Error('无法连接后端，请确认后端已启动。')
    error.network = true
    error.cause = cause
    throw error
  }

  if (response.status === 401 && retry && !isAuthRequest(path) && getRefreshToken()) {
    try {
      await refreshAccessToken()
      return request(path, options, false)
    } catch {
      expireSession()
    }
  }

  if (response.status === 401 && !isAuthRequest(path)) {
    expireSession()
  }
  return parseResponse(response)
}

export const api = {
  get: (path) => request(path),
  post: (path, body) => request(path, { method: 'POST', body }),
  upload: (path, formData) => request(path, { method: 'POST', body: formData }),
  put: (path, body) => request(path, { method: 'PUT', body }),
  delete: (path, body) => request(path, { method: 'DELETE', body })
}
