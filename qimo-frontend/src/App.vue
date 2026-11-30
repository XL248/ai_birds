<script setup>
import { onMounted, ref } from 'vue'
import { RouterLink, RouterView } from 'vue-router'
import { Menu, X } from 'lucide-vue-next'
import AuthModal from './components/AuthModal.vue'
import BirdChatPanel from './components/BirdChatPanel.vue'
import { useSessionStore } from './stores/session.js'

const session = useSessionStore()
const menuOpen = ref(false)
const userMenuOpen = ref(false)

onMounted(() => session.refresh())

function closeMenu() {
  menuOpen.value = false
  userMenuOpen.value = false
}

async function logout() {
  await session.logout()
  closeMenu()
}
</script>

<template>
  <div class="app-shell">
    <header class="navbar">
      <div class="container nav-container">
        <RouterLink class="logo" to="/birds" @click="closeMenu"><i class="fas fa-feather-alt"></i> 羽翼守望者</RouterLink>
        <div class="nav-gif"><img src="/image/top_yelu.gif" alt="夜鹭" /></div>
        <nav aria-label="主导航">
          <ul class="nav-links" :class="{ active: menuOpen }">
            <li><RouterLink to="/birds" @click="closeMenu">鸟类图鉴</RouterLink></li>
            <li><RouterLink to="/me" @click="closeMenu">我的记录</RouterLink></li>
            <li><RouterLink to="/community" @click="closeMenu">社区</RouterLink></li>
            <li class="nav-auth-area" :class="{ 'nav-auth-area-open': userMenuOpen }">
              <template v-if="session.user">
                <div class="nav-user-menu">
                  <button class="nav-user-name nav-dropdown-toggle" type="button" @click="userMenuOpen = !userMenuOpen"><i class="fas fa-feather-alt"></i> {{ session.user.username }} <i class="fas fa-caret-down"></i></button>
                  <div class="nav-user-dropdown" :class="{ open: userMenuOpen }">
                    <RouterLink v-if="session.hasPermission('admin.rbac.manage')" to="/admin/rbac" @click="closeMenu"><i class="fas fa-shield-alt"></i>权限分配</RouterLink>
                    <RouterLink v-if="session.hasPermission('bird.catalog.manage')" to="/admin/catalog" @click="closeMenu"><i class="fas fa-images"></i>物种审核</RouterLink>
                    <button class="nav-logout-btn" type="button" @click="logout"><i class="fas fa-sign-out-alt"></i>退出</button>
                  </div>
                </div>
              </template>
              <template v-else>
                <a href="#login" class="nav-login-btn" @click.prevent="session.openAuth('login')"><i class="fas fa-user"></i> 登录</a>
              </template>
            </li>
          </ul>
          <button class="menu-toggle" type="button" :aria-label="menuOpen ? '关闭导航' : '打开导航'" @click="menuOpen = !menuOpen">
            <X v-if="menuOpen" :size="22" />
            <Menu v-else :size="22" />
          </button>
        </nav>
      </div>
    </header>

    <main id="main-content">
      <RouterView />
    </main>

    <footer class="footer">
      <div class="container">
        <div class="footer-content">
          <RouterLink class="footer-logo" to="/birds"><i class="fas fa-feather-alt"></i> 羽翼守望者</RouterLink>
          <div class="footer-text">
            <p>🌱 与自然共生 · 为鸟类护航 🌱</p>
            <p class="copyright">© 绿水青山，就是金山银山 | created by bxy，hqp，tsy</p>
          </div>
        </div>
      </div>
    </footer>

    <AuthModal />
    <BirdChatPanel v-if="session.user && session.hasPermission('ai.chat')" />
  </div>
</template>
