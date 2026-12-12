import { defineStore } from 'pinia'
import { api, AUTH_EXPIRED_EVENT } from '../api.js'
import {
  clearTokens,
  getAccessToken,
  getRefreshToken,
  saveTokens
} from '../auth/tokenStorage.js'

let restorePromise = null

export const useSessionStore = defineStore('session', {
  state: () => ({
    user: null,
    ready: false,
    authOpen: false,
    authMode: 'login',
    busy: false
  }),
  actions: {
    openAuth(mode = 'login') {
      this.authMode = mode
      // 复位 busy：上一次提交若因热更新/页面切换中断，弹窗会永远停在“请稍候”。
      this.busy = false
      this.authOpen = true
    },
    async refresh() {
      if (!getAccessToken() && !getRefreshToken()) {
        this.user = null
        this.ready = true
        return null
      }
      try {
        const result = await api.get('/api/auth/me')
        this.user = result.loggedIn
          ? {
              id: result.id,
              username: result.username,
              nickname: result.nickname,

              avatar: result.avatar || '',
              email: result.email,
              roles: result.roles || [],
              permissions: result.permissions || []
            }
          : null
        if (!result.loggedIn) clearTokens()
        return this.user
      } catch (error) {
        if (error.unauthorized) {
          clearTokens()
          this.user = null
        }
        throw error
      } finally {
        this.ready = true
      }
    },
    async restore() {
      if (!restorePromise) {
        restorePromise = this.refresh().catch((error) => {
          // 会话恢复失败（后端不可达、令牌失效）不向上抛：调用方按未登录继续渲染，
          // 否则路由守卫会 reject、<RouterView> 不渲染，整页白屏。
          console.warn('会话恢复失败，按未登录状态继续', error?.message || error)
          return null
        }).finally(() => {
          restorePromise = null
        })
      }
      return restorePromise
    },
    applyToken(token) {
      saveTokens(token.accessToken, token.refreshToken)
    },
    async loginWithPassword(username, password, captcha) {
      this.busy = true
      try {
        const result = await api.post('/api/auth/login', {
          loginType: 'PASSWORD',
          username,
          password,
          captchaChallengeId: captcha?.challengeId,
          captchaAnswer: captcha?.answer
        })
        this.applyToken(result.token)
        await this.refresh()
        this.authOpen = false
        return result
      } finally {
        this.busy = false
      }
    },
    async loginWithEmailCode(email, emailCode) {
      this.busy = true
      try {
        const result = await api.post('/api/auth/login', {
          loginType: 'EMAIL_CODE',
          email,
          emailCode
        })
        this.applyToken(result.token)
        await this.refresh()
        this.authOpen = false
        return result
      } finally {
        this.busy = false
      }
    },
    async register({ username, password, email, emailCode }) {
      this.busy = true
      try {
        const result = await api.post('/api/auth/register', {
          username,
          password,
          email,
          emailCode
        })
        this.applyToken(result.token)
        await this.refresh()
        this.authOpen = false
        return result
      } finally {
        this.busy = false
      }
    },
    async sendEmailCode(email, purpose, captcha) {
      return api.post('/api/auth/email-code', {
        email,
        purpose,
        captchaChallengeId: captcha?.challengeId,
        captchaAnswer: captcha?.answer
      })
    },
    async logout() {
      try {
        if (getAccessToken()) await api.post('/api/auth/logout', {})
      } finally {
        this.clearSession()
      }
    },
    clearSession() {
      clearTokens()
      this.user = null
      this.ready = true
    },
    handleAuthExpired() {
      this.clearSession()
    },
    hasRole(roleCode) {
      return this.user?.roles?.includes(roleCode) || false
    },
    hasPermission(permissionCode) {
      return this.user?.permissions?.includes(permissionCode) || false
    }
  }
})

window.addEventListener(AUTH_EXPIRED_EVENT, () => {
  useSessionStore().handleAuthExpired()
})
