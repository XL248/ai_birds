<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import {
  ArrowRight,
  Bird,
  BookOpen,
  Feather,
  LogIn,
  LogOut,
  Menu,
  Shield,
  User,
  X
} from 'lucide-vue-next'
import AuthModal from './components/AuthModal.vue'
import BirdChatPanel from './components/BirdChatPanel.vue'
import SplashIntro from './components/SplashIntro.vue'
import { playSplash } from './utils/splash'
import { useSessionStore } from './stores/session.js'

const session = useSessionStore()
const route = useRoute()
const onCommunity = computed(() => route.path === '/community' && route.query.tab !== 'leaderboard')
const onLeaderboard = computed(() => route.path === '/community' && route.query.tab === 'leaderboard')
const isHome = computed(() => route.path === '/')
// 这几页用同一张秋林照片做整页背景（图鉴/我的记录/社区/排行榜）
const photoBgPaths = ['/birds', '/me', '/community', '/leaderboard']
const photoBackdrop = computed(() => photoBgPaths.includes(route.path))
watch(photoBackdrop, (on) => {
  document.documentElement.classList.toggle('photo-bg', on)
}, { immediate: true })
const menuOpen = ref(false)
const userMenuOpen = ref(false)

const displayName = computed(() => session.user?.username || '守望者')
const avatarChar = computed(() => (session.user?.username || 'G').slice(0, 1).toUpperCase())

// 与路由守卫共用同一份 single-flight 请求，登录态恢复失败也不抛未处理的 Promise
const MOTION_SELECTOR = [
  '.home-head', '.habitat-card', '.side-card', '.band-head', '.today-bar',
  '.bird-result-card', '.bird-filter-panel', '.journal-card', '.journal-hero',
  '.profile-card', '.star-head', '.quote-panel', '.bird-detail-panel'
].join(',')

let io = null

function bindTilt(el) {
  if (el.dataset.tilt) return
  el.dataset.tilt = '1'
  el.classList.add('tilt')
  el.addEventListener('pointermove', (event) => {
    const r = el.getBoundingClientRect()
    const px = (event.clientX - r.left) / Math.max(1, r.width) - 0.5
    const py = (event.clientY - r.top) / Math.max(1, r.height) - 0.5
    el.style.setProperty('--rx', (-py * 5.5).toFixed(2) + 'deg')
    el.style.setProperty('--ry', (px * 7.5).toFixed(2) + 'deg')
  }, { passive: true })
  el.addEventListener('pointerleave', () => {
    el.style.setProperty('--rx', '0deg')
    el.style.setProperty('--ry', '0deg')
  })
}

function scanMotion() {
  if (!io) return
  document.querySelectorAll(MOTION_SELECTOR).forEach((el, index) => {
    if (!el.dataset.motion) {
      el.dataset.motion = '1'
      el.classList.add('motion-in')
      el.style.setProperty('--md', Math.min(index, 8) * 40 + 'ms')
      io.observe(el)
    }
    /* 首页 8 张大卡不再做指针倾斜：每帧改 transform 太贵，只有小结果卡保留 */
    if (el.classList.contains('bird-result-card')) bindTilt(el)
  })
}

/* 首屏 90 帧采样：平均帧间隔 > 24ms（≈42fps）就自动切省电模式 */
function samplePerf() {
  let frames = 0
  let start = 0
  function tick(ts) {
    if (!start) start = ts
    frames += 1
    if (frames < 90) {
      requestAnimationFrame(tick)
      return
    }
    const avg = (ts - start) / frames
    if (avg > 24) {
      document.documentElement.classList.add('lite')
      window.removeEventListener('pointermove', onGlowMove)
    }
  }
  requestAnimationFrame(tick)
}

let glowFrame = 0
function onGlowMove(event) {
  if (glowFrame) return
  glowFrame = requestAnimationFrame(() => {
    glowFrame = 0
    const glow = document.querySelector('.cursor-glow')
    if (glow) glow.style.transform = `translate3d(${event.clientX}px, ${event.clientY}px, 0)`
  })
}

const fps = ref(0)
const showFps = ref(false)

function startFpsMeter() {
  showFps.value = true
  let last = performance.now()
  let frames = 0
  function tick(now) {
    frames += 1
    if (now - last >= 500) {
      fps.value = Math.round((frames * 1000) / (now - last))
      frames = 0
      last = now
    }
    requestAnimationFrame(tick)
  }
  requestAnimationFrame(tick)
}

let scrollTimer = 0
function markScrolling() {
  const root = document.documentElement
  if (!root.classList.contains('is-scrolling')) root.classList.add('is-scrolling')
  window.clearTimeout(scrollTimer)
  scrollTimer = window.setTimeout(() => root.classList.remove('is-scrolling'), 140)
}

onMounted(() => {
  window.addEventListener('scroll', markScrolling, { passive: true })
  const params = new URLSearchParams(location.search)
  if (params.has('lite')) document.documentElement.classList.add('lite')
  if (params.has('perf')) startFpsMeter()
  session.restore()
  if (!window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
    window.addEventListener('pointermove', onGlowMove, { passive: true })
  }
  if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return
  io = new IntersectionObserver((entries) => {
    for (const entry of entries) {
      if (!entry.isIntersecting) continue
      entry.target.classList.add('is-in')
      io.unobserve(entry.target)
    }
  }, { rootMargin: '0px 0px -8% 0px', threshold: 0.08 })
  scanMotion()
  window.setTimeout(scanMotion, 320)
  samplePerf()
})

watch(() => route.fullPath, () => window.setTimeout(scanMotion, 260))

onBeforeUnmount(() => {
  window.removeEventListener('pointermove', onGlowMove)
  io?.disconnect()
  io = null
})

function onBrandClick() {
  closeMenu()
  playSplash()
}

function closeMenu() {
  menuOpen.value = false
  userMenuOpen.value = false
}

function toggleUserMenu() {
  userMenuOpen.value = !userMenuOpen.value
}

async function logout() {
  await session.logout()
  closeMenu()
}
</script>

<template>
  <div class="app-shell">
    <div class="cursor-glow" aria-hidden="true"></div>
    <SplashIntro />
    <div v-if="showFps" class="fps-meter" aria-hidden="true">{{ fps }} fps</div>
    <div class="site-bg" :class="{ 'is-home': isHome }" aria-hidden="true">
      <span class="bg-sun"></span>
      <span class="bg-ribbon r1"></span>
      <span class="bg-ribbon r2"></span>
      <span class="bg-dust"></span>
      <span class="bg-veil"></span>
    </div>
    <div v-if="photoBackdrop" class="page-backdrop" aria-hidden="true"></div>
    <header class="site-header">
      <div class="header-inner">
        <RouterLink class="brand" to="/" @click="onBrandClick">
          <span class="brand-mark"><Feather :size="18" /></span>
          <span>
            羽翼守望者
            <small>BIRD WATCHER</small>
          </span>
        </RouterLink>

        <nav class="main-nav" :class="{ 'is-open': menuOpen }" aria-label="主导航">
          <RouterLink to="/" :class="{ active: $route.path === '/' }" @click="closeMenu">首页</RouterLink>
          <RouterLink to="/birds" :class="{ active: $route.path.startsWith('/birds') }" @click="closeMenu">鸟类图鉴</RouterLink>
          <RouterLink to="/random" :class="{ active: $route.path === '/random' }" @click="closeMenu">随机看鸟</RouterLink>
          <RouterLink to="/me" :class="{ active: $route.path === '/me' }" @click="closeMenu">我的记录</RouterLink>
          <RouterLink to="/community" :class="{ active: onCommunity }" @click="closeMenu">社区</RouterLink>
          <RouterLink to="/community?tab=leaderboard" :class="{ active: onLeaderboard }" @click="closeMenu">排行榜</RouterLink>
          <RouterLink v-if="session.hasPermission('admin.rbac.manage')" to="/admin/rbac" :class="{ active: $route.path.startsWith('/admin/rbac') }" @click="closeMenu">权限分配</RouterLink>
          <RouterLink v-if="session.hasPermission('bird.catalog.manage')" to="/admin/catalog" :class="{ active: $route.path.startsWith('/admin/catalog') }" @click="closeMenu">物种审核</RouterLink>
          <RouterLink v-if="session.user" class="mobile-profile-link" to="/me" @click="closeMenu">我的账号</RouterLink>
        </nav>

        <div class="header-actions">
          <template v-if="session.user">
            <div class="account-menu">
              <button class="account-link" type="button" :aria-expanded="userMenuOpen" @click="toggleUserMenu">
                <span class="account-avatar" :class="{ 'has-photo': session.user?.avatar }" :style="session.user?.avatar ? { backgroundImage: `url(${session.user.avatar})` } : {}">{{ session.user?.avatar ? '' : avatarChar }}</span>
                <span>{{ displayName }}</span>
              </button>
              <div v-if="userMenuOpen" class="account-dropdown">
                <RouterLink to="/me" @click="closeMenu"><User :size="14" /> 个人中心</RouterLink>
                <RouterLink v-if="session.hasPermission('admin.rbac.manage')" to="/admin/rbac" @click="closeMenu"><Shield :size="14" /> 权限分配</RouterLink>
                <RouterLink v-if="session.hasPermission('bird.catalog.manage')" to="/admin/catalog" @click="closeMenu"><Bird :size="14" /> 物种审核</RouterLink>
                <button type="button" class="danger" @click="logout"><LogOut :size="14" /> 退出登录</button>
              </div>
            </div>
            <button class="icon-button logout-button" type="button" aria-label="退出登录" @click="logout">
              <LogOut :size="16" />
            </button>
          </template>


          <button v-else class="button button-primary button-small" type="button" @click="session.openAuth('login')">
            <LogIn :size="15" /> 登录
          </button>
          <button class="icon-button mobile-menu-button" type="button" :aria-label="menuOpen ? '关闭导航' : '打开导航'" :aria-expanded="menuOpen" @click="menuOpen = !menuOpen">
            <X v-if="menuOpen" :size="20" />
            <Menu v-else :size="20" />
          </button>
        </div>
      </div>
    </header>

    <main id="main-content">
      <div :class="{ 'page-frame': photoBackdrop }">
        <RouterView v-slot="{ Component }">
          <Transition name="page" mode="out-in">
            <component :is="Component" />
          </Transition>
        </RouterView>
      </div>
    </main>

    <footer class="site-footer">
      <RouterLink class="footer-brand" to="/">
        <Feather :size="14" /> 羽翼守望者
      </RouterLink>
      <span>© {{ new Date().getFullYear() }} 与自然共生 · 为鸟类护航</span>
      <RouterLink to="/birds">开始观鸟 <ArrowRight :size="12" /></RouterLink>
    </footer>

    <AuthModal />
    <Teleport to="body">
      <BirdChatPanel v-if="session.user && session.hasPermission('ai.chat')" />
    </Teleport>

    <div class="page-sides" aria-hidden="true">
      <span class="page-side page-side--left"></span>
      <span class="page-side page-side--right"></span>
    </div>
  </div>
</template>

<style scoped>
.account-menu { position: relative; }

.account-dropdown {
  position: absolute;
  z-index: 80;
  top: calc(100% + 8px);
  right: 0;
  min-width: 168px;
  padding: 6px;
  border: 1px solid var(--border-subtle);
  border-radius: var(--radius);
  background: var(--surface);
  box-shadow: var(--shadow-lg);
  animation: drop-in 160ms cubic-bezier(.22, 1, .36, 1);
}

@keyframes drop-in {
  from { opacity: 0; transform: translateY(-6px); }
  to { opacity: 1; transform: none; }
}

.account-dropdown a,
.account-dropdown button {
  display: flex;
  align-items: center;
  gap: 9px;
  width: 100%;
  padding: 9px 11px;
  border: 0;
  border-radius: var(--radius-xs);
  background: transparent;
  color: var(--text);
  font-size: 12px;
  text-align: left;
  transition: background var(--dur-fast) var(--ease), color var(--dur-fast) var(--ease);
}

.account-dropdown a:hover { background: var(--brand-soft); color: var(--brand-deep); }
.account-dropdown button.danger { color: var(--danger-500); }
.account-dropdown button.danger:hover { background: var(--danger-50); }

.footer-brand { display: inline-flex; align-items: center; gap: 7px; color: var(--brand); font-weight: 700; }

@media (max-width: 768px) {
  .account-dropdown { right: auto; left: 0; }
  .account-link > span:last-child { display: none; }
}
/* 有头像图片时，徽章显示照片而不是首字母 */
.account-avatar.has-photo {
  background-size: cover;
  background-position: center;
  color: transparent;
}
</style>

<style>
.fps-meter {
  position: fixed;
  left: 12px;
  bottom: 12px;
  z-index: 99;
  padding: 4px 10px;
  border-radius: 999px;
  background: rgba(12, 26, 21, .72);
  color: #f2efe4;
  font: 12px/1.4 ui-monospace, Menlo, monospace;
  pointer-events: none;
}
</style>
