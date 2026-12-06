const ACCESS_TOKEN_KEY = 'ai-birds.access-token'
const REFRESH_TOKEN_KEY = 'ai-birds.refresh-token'

export function getAccessToken() {
  return sessionStorage.getItem(ACCESS_TOKEN_KEY)
}

export function getRefreshToken() {
  return sessionStorage.getItem(REFRESH_TOKEN_KEY)
}

export function saveTokens(accessToken, refreshToken) {
  if (accessToken) sessionStorage.setItem(ACCESS_TOKEN_KEY, accessToken)
  else sessionStorage.removeItem(ACCESS_TOKEN_KEY)
  if (refreshToken) sessionStorage.setItem(REFRESH_TOKEN_KEY, refreshToken)
  else sessionStorage.removeItem(REFRESH_TOKEN_KEY)
}

export function clearTokens() {
  sessionStorage.removeItem(ACCESS_TOKEN_KEY)
  sessionStorage.removeItem(REFRESH_TOKEN_KEY)
}
