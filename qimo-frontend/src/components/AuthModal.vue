<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { Bird, LoaderCircle, Mail, X } from 'lucide-vue-next'
import AuthBirds from './AuthBirds.vue'
import AuthCaptcha from './AuthCaptcha.vue'
import { useSessionStore } from '../stores/session.js'

const session = useSessionStore()
const loginMode = ref('PASSWORD')
const username = ref('')
const password = ref('')
const confirmation = ref('')
const email = ref('')
const emailCode = ref('')
const error = ref('')
const message = ref('')
const sendingCode = ref(false)
const countdown = ref(0)
const emailCaptcha = ref(null)
const emailCaptchaKey = ref(0)
const loginCaptchaRequired = ref(false)
const loginCaptcha = ref(null)
const loginCaptchaKey = ref(0)
let countdownTimer

const isRegister = computed(() => session.authMode === 'register')
const canSendCode = computed(() => countdown.value === 0 && !sendingCode.value)
const codePurpose = computed(() => isRegister.value ? 'REGISTER' : 'LOGIN')

watch(() => session.authOpen, (open) => {
  if (!open) return
  error.value = ''
  message.value = ''
  loginCaptchaRequired.value = false
  loginCaptcha.value = null
  emailCaptcha.value = null
  emailCaptchaKey.value += 1
  loginCaptchaKey.value += 1
})

function resetMessages() {
  error.value = ''
  message.value = ''
}

function switchAuthMode() {
  session.authMode = isRegister.value ? 'login' : 'register'
  resetMessages()
  emailCode.value = ''
  emailCaptcha.value = null
  emailCaptchaKey.value += 1
}

function switchLoginMode(mode) {
  loginMode.value = mode
  resetMessages()
  loginCaptchaRequired.value = false
  loginCaptcha.value = null
  loginCaptchaKey.value += 1
}

async function submit() {
  resetMessages()
  if (isRegister.value && password.value !== confirmation.value) {
    error.value = '两次输入的密码不一致。'
    return
  }
  try {
    if (isRegister.value) {
      await session.register({
        username: username.value.trim(),
        password: password.value,
        email: email.value.trim(),
        emailCode: emailCode.value.trim()
      })
    } else if (loginMode.value === 'EMAIL_CODE') {
      await session.loginWithEmailCode(email.value.trim(), emailCode.value.trim())
    } else {
      await session.loginWithPassword(
        username.value.trim(),
        password.value,
        loginCaptchaRequired.value ? loginCaptcha.value : null
      )
    }
    password.value = ''
    confirmation.value = ''
    emailCode.value = ''
  } catch (submitError) {
    const code = submitError.payload?.code
    if (code === 'CAPTCHA_REQUIRED' || code === 'CAPTCHA_INVALID') {
      loginCaptchaRequired.value = true
      loginCaptcha.value = null
      loginCaptchaKey.value += 1
    }
    if (code === 'EMAIL_CODE_INVALID') {
      emailCode.value = ''
      emailCaptcha.value = null
      emailCaptchaKey.value += 1
    }
    error.value = submitError.message || '操作失败，请稍后再试。'
  }
}

async function sendCode() {
  resetMessages()
  if (!email.value.trim()) {
    error.value = '请先填写邮箱。'
    return
  }
  if (!emailCaptcha.value) {
    error.value = '请先完成图形验证码。'
    return
  }
  sendingCode.value = true
  try {
    const result = await session.sendEmailCode(
      email.value.trim(),
      codePurpose.value,
      emailCaptcha.value
    )
    message.value = '如果邮箱可用，验证码已发送，请检查收件箱和垃圾箱。'
    startCountdown(result.retryAfterSeconds || 60)
    emailCaptcha.value = null
    emailCaptchaKey.value += 1
  } catch (sendError) {
    const code = sendError.payload?.code
    if (code === 'EMAIL_CODE_TOO_FREQUENT' || code === 'RATE_LIMITED') {
      startCountdown(60)
    }
    if (code === 'CAPTCHA_INVALID' || code === 'CAPTCHA_REQUIRED') {
      emailCaptcha.value = null
      emailCaptchaKey.value += 1
    }
    error.value = sendError.message || '验证码发送失败。'
  } finally {
    sendingCode.value = false
  }
}

function startCountdown(seconds) {
  countdown.value = seconds
  if (countdownTimer) clearInterval(countdownTimer)
  countdownTimer = setInterval(() => {
    countdown.value -= 1
    if (countdown.value <= 0) {
      clearInterval(countdownTimer)
      countdownTimer = undefined
      countdown.value = 0
    }
  }, 1000)
}

function onKeydown(event) {
  if (event.key === 'Escape') session.authOpen = false
}

onMounted(() => {
  window.addEventListener('keydown', onKeydown)
  if (new URLSearchParams(window.location.search).has('auth')) session.authOpen = true
})
onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKeydown)
  if (countdownTimer) clearInterval(countdownTimer)
})
</script>

<template>
  <Teleport to="body">
    <div v-if="session.authOpen" class="modal-backdrop" @click.self="session.authOpen = false">
      <section class="auth-modal auth-modal-wide" role="dialog" aria-modal="true" aria-labelledby="auth-title">
        <button class="modal-close icon-button" type="button" aria-label="关闭" @click="session.authOpen = false"><X :size="19" /></button>
        <AuthBirds class="auth-visual" />
        <div class="auth-pane">
        <div class="auth-icon"><Bird :size="23" /></div>
        <p class="eyebrow">WINGWATCH ACCOUNT</p>
        <h2 id="auth-title">{{ isRegister ? '加入观鸟同行者' : '欢迎回来' }}</h2>
        <p class="auth-lead">
          {{ isRegister ? '验证邮箱后创建账号，保存你的观鸟记录。' : '使用密码或邮箱验证码继续你的自然观察。' }}
        </p>

        <div v-if="!isRegister" class="auth-mode-switch" role="tablist" aria-label="登录方式">
          <button type="button" :class="{ selected: loginMode === 'PASSWORD' }" @click="switchLoginMode('PASSWORD')">账号密码</button>
          <button type="button" :class="{ selected: loginMode === 'EMAIL_CODE' }" @click="switchLoginMode('EMAIL_CODE')"><Mail :size="14" /> 邮箱验证码</button>
        </div>

        <form class="stack-form" @submit.prevent="submit">
          <template v-if="isRegister || loginMode === 'PASSWORD'">
            <label>用户名
              <input v-model="username" name="username" autocomplete="username" minlength="2" maxlength="32" required placeholder="2–32 个字符" />
            </label>
            <label>密码
              <input v-model="password" name="password" type="password" :autocomplete="isRegister ? 'new-password' : 'current-password'" minlength="6" maxlength="64" required placeholder="至少 6 个字符" />
            </label>
            <label v-if="isRegister">确认密码
              <input v-model="confirmation" type="password" autocomplete="new-password" minlength="6" maxlength="64" required placeholder="再输入一次密码" />
            </label>
          </template>

          <template v-if="isRegister || loginMode === 'EMAIL_CODE'">
            <label>邮箱
              <input v-model="email" type="email" autocomplete="email" maxlength="254" required placeholder="name@example.com" />
            </label>
            <div class="auth-captcha-block">
              <span>发送验证码前的人机验证</span>
              <AuthCaptcha :purpose="codePurpose" :reset-key="emailCaptchaKey" @change="emailCaptcha = $event" />
            </div>
            <label>邮箱验证码
              <span class="auth-code-row">
                <input v-model="emailCode" inputmode="numeric" autocomplete="one-time-code" pattern="[0-9]{6}" maxlength="6" required placeholder="6 位验证码" />
                <button type="button" :disabled="!canSendCode" @click="sendCode">
                  {{ countdown > 0 ? `${countdown}s 后重发` : sendingCode ? '发送中…' : '发送验证码' }}
                </button>
              </span>
            </label>
          </template>

          <div v-if="!isRegister && loginMode === 'PASSWORD' && loginCaptchaRequired" class="auth-captcha-block">
            <span>登录失败次数较多，请完成人机验证</span>
            <AuthCaptcha purpose="LOGIN" :reset-key="loginCaptchaKey" @change="loginCaptcha = $event" />
          </div>

          <p v-if="error" class="form-message is-error" role="alert">{{ error }}</p>
          <p v-if="message" class="form-message is-success" role="status">{{ message }}</p>
          <button class="button button-primary submit-button" type="submit" :disabled="session.busy">
            <LoaderCircle v-if="session.busy" class="spin" :size="17" />
            {{ session.busy ? '请稍候' : isRegister ? '创建并登录' : '登录' }}
          </button>
        </form>

        <button class="auth-switch" type="button" @click="switchAuthMode">
          {{ isRegister ? '已有账号？返回登录' : '还没有账号？邮箱注册' }}
        </button>
        </div>
      </section>
    </div>
  </Teleport>
</template>

<style scoped>
.auth-modal-wide {
  width: min(880px, 100%);
  padding: 0;
  overflow: hidden;
  display: grid;
  grid-template-columns: 340px minmax(0, 1fr);
  align-items: stretch;
}
.auth-visual { position: relative; min-height: 520px; }

.auth-pane {
  padding: 34px 34px 26px;
  max-height: calc(100vh - 32px);
  overflow-y: auto;
}

@media (max-width: 760px) {
  .auth-modal-wide { grid-template-columns: 1fr; width: min(480px, 100%); overflow-y: auto; }
  .auth-visual { display: none; }
  .auth-pane { padding: 26px 22px 20px; max-height: none; }
}
.auth-mode-switch { display: grid; grid-template-columns: 1fr 1fr; gap: 5px; margin: 18px 0; padding: 4px; background: #edf3ee; }
.auth-mode-switch button { min-height: 34px; display: flex; align-items: center; justify-content: center; gap: 5px; border: 0; background: transparent; color: #728078; font-size: 11px; cursor: pointer; }
.auth-mode-switch button.selected { background: #fff; color: var(--forest); box-shadow: 0 3px 12px rgba(20,52,35,.08); }
.auth-captcha-block { display: grid; gap: 7px; color: #41564a; font-size: 11px; font-weight: 600; }
.auth-code-row { display: grid; grid-template-columns: minmax(0, 1fr) auto; gap: 8px; }
.auth-code-row button { padding: 0 12px; border: 1px solid #cfdad1; background: #edf3ee; color: var(--forest); font-size: 10px; cursor: pointer; white-space: nowrap; }
.auth-code-row button:disabled { cursor: not-allowed; opacity: .55; }
@media (max-width: 520px) {
  .auth-code-row { grid-template-columns: 1fr; }
  .auth-code-row button { min-height: 38px; }
}
</style>
