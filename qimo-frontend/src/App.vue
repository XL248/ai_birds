<script setup>
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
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
import { useSessionStore } from './stores/session.js'

const session = useSessionStore()
const menuOpen = ref(false)
const userMenuOpen = ref(false)

const displayName = computed(() => session.user?.username || '守望者')
const avatarChar = computed(() => (session.user?.username || 'G').slice(0, 1).toUpperCase())

// 与路由守卫共用同一份 single-flight 请求，登录态恢复失败也不抛未处理的 Promise
onMounted(() => {
  session.restore()
})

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
    <header class="site-header">
      <div class="header-inner">
        <RouterLink class="brand" to="/" @click="closeMenu">
          <span class="brand-mark"><Feather :size="18" /></span>
          <span>
            羽翼守望者
            <small>BIRD WATCHER</small>
          </span>
        </RouterLink>

        <nav class="main-nav" :class="{ 'is-open': menuOpen }" aria-label="主导航">
          <RouterLink to="/" :class="{ active: $route.path === '/' }" @click="closeMenu">首页</RouterLink>
          <RouterLink to="/birds" :class="{ active: $route.path.startsWith('/birds') }" @click="closeMenu">鸟类图鉴</RouterLink>
          <RouterLink to="/me" :class="{ active: $route.path === '/me' }" @click="closeMenu">我的记录</RouterLink>
          <RouterLink to="/community" :class="{ active: $route.path === '/community' }" @click="closeMenu">社区</RouterLink>
          <RouterLink to="/leaderboard" :class="{ active: $route.path === '/leaderboard' }" @click="closeMenu">排行榜</RouterLink>
          <RouterLink v-if="session.hasPermission('admin.rbac.manage')" to="/admin/rbac" :class="{ active: $route.path.startsWith('/admin/rbac') }" @click="closeMenu">权限分配</RouterLink>
          <RouterLink v-if="session.hasPermission('bird.catalog.manage')" to="/admin/catalog" :class="{ active: $route.path.startsWith('/admin/catalog') }" @click="closeMenu">物种审核</RouterLink>
          <RouterLink v-if="session.user" class="mobile-profile-link" to="/me" @click="closeMenu">我的账号</RouterLink>
        </nav>

        <div class="header-actions">
          <template v-if="session.user">
            <div class="account-menu">
              <button class="account-link" type="button" :aria-expanded="userMenuOpen" @click="toggleUserMenu">
                <span class="account-avatar">{{ avatarChar }}</span>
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
      <RouterView />
    </main>

    <footer class="site-footer">
      <RouterLink class="footer-brand" to="/">
        <Feather :size="14" /> 羽翼守望者
      </RouterLink>
      <span>© {{ new Date().getFullYear() }} 与自然共生 · 为鸟类护航</span>
      <RouterLink to="/birds">开始观鸟 <ArrowRight :size="12" /></RouterLink>
    </footer>

    <AuthModal />
    <BirdChatPanel v-if="session.user && session.hasPermission('ai.chat')" />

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
</style>
