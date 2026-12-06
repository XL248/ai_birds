<script setup>
import { computed, watch } from 'vue'
import { LockKeyhole, LogIn, RotateCcw, ShieldAlert } from 'lucide-vue-next'
import { useRoute, useRouter } from 'vue-router'
import { useSessionStore } from '../stores/session.js'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const needsLogin = computed(() => route.query.reason === 'login' || !session.user)
const redirect = computed(() => {
  const value = String(route.query.redirect || '/')
  return value.startsWith('/') ? value : '/'
})
const requiredPermission = computed(() =>
  typeof route.query.permission === 'string' ? route.query.permission : '')

watch(() => session.user, (user) => {
  if (!user) return
  if (!requiredPermission.value || session.hasPermission(requiredPermission.value)) {
    router.replace(redirect.value)
  }
})

function retry() {
  if (!session.user) {
    session.openAuth('login')
    return
  }
  if (!requiredPermission.value || session.hasPermission(requiredPermission.value)) {
    router.replace(redirect.value)
  }
}
</script>

<template>
  <section class="forbidden-page page-width">
    <span class="forbidden-icon"><LogIn v-if="needsLogin" :size="25" /><ShieldAlert v-else :size="25" /></span>
    <p class="eyebrow">ACCESS CONTROL</p>
    <h1>{{ needsLogin ? '请先登录' : '当前账号无权访问' }}</h1>
    <p>{{ needsLogin ? '登录后系统会按你的角色恢复可访问的菜单与操作。' : '需要超级管理员角色和权限管理权限点才能进入此页面。' }}</p>
    <div class="forbidden-actions">
      <button class="button button-primary" type="button" @click="retry"><LogIn v-if="needsLogin" :size="16" /><RotateCcw v-else :size="16" />{{ needsLogin ? '登录账号' : '重新检查权限' }}</button>
      <RouterLink class="button button-outline" to="/">返回首页</RouterLink>
    </div>
    <div v-if="requiredPermission" class="required-permission"><LockKeyhole :size="14" /> 需要权限：<code>{{ requiredPermission }}</code></div>
  </section>
</template>

<style scoped>
.forbidden-page { min-height: 520px; display: flex; flex-direction: column; align-items: center; justify-content: center; padding-block: 68px 100px; text-align: center; }
.forbidden-icon { width: 54px; height: 54px; display: grid; place-items: center; margin-bottom: 18px; border-radius: 50%; background: #e7efe9; color: var(--forest); }
.forbidden-page h1 { margin: 0; font-size: 32px; }
.forbidden-page > p:not(.eyebrow) { max-width: 490px; margin: 12px 0 0; color: var(--muted); font-size: 13px; line-height: 1.8; }
.forbidden-actions { display: flex; gap: 9px; margin-top: 23px; }
.required-permission { display: flex; align-items: center; gap: 5px; margin-top: 24px; padding: 8px 11px; border: 1px solid var(--line); background: #f7faf7; color: #7b8a81; font-size: 10px; }
.required-permission code { color: var(--forest); }
@media (max-width: 560px) {
  .forbidden-page { min-height: 430px; padding-block: 52px 70px; }
  .forbidden-page h1 { font-size: 26px; }
  .forbidden-actions { width: 100%; flex-direction: column; }
  .forbidden-actions .button { width: 100%; }
}
</style>
