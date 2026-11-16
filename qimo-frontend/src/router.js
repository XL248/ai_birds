import { createRouter, createWebHistory } from 'vue-router'
import HomePage from './pages/HomePage.vue'
import BirdCatalogPage from './pages/BirdCatalogPage.vue'
import BirdDetailPage from './pages/BirdDetailPage.vue'
import DiaryPage from './pages/DiaryPage.vue'
import LeaderboardPage from './pages/LeaderboardPage.vue'
import ProfilePage from './pages/ProfilePage.vue'
import AdminRbacPage from './pages/AdminRbacPage.vue'
import ForbiddenPage from './pages/ForbiddenPage.vue'
import { useSessionStore } from './stores/session.js'

const router = createRouter({
  history: createWebHistory(),
  scrollBehavior() {
    return { top: 0 }
  },
  routes: [
    { path: '/', component: HomePage },
    { path: '/birds', component: BirdCatalogPage },
    { path: '/birds/:slug', component: BirdDetailPage },
    { path: '/diary', component: DiaryPage },
    { path: '/leaderboard', component: LeaderboardPage },
    { path: '/profile', component: ProfilePage },
    {
      path: '/admin/rbac',
      component: AdminRbacPage,
      meta: { requiresAuth: true, permission: 'admin.rbac.manage' }
    },
    { path: '/403', component: ForbiddenPage },
    { path: '/:pathMatch(.*)*', redirect: '/' }
  ]
})

router.beforeEach(async (to) => {
  const session = useSessionStore()
  if (!session.ready) await session.refresh()

  if (to.meta.requiresAuth && !session.user) {
    return {
      path: '/403',
      query: { reason: 'login', redirect: to.fullPath }
    }
  }
  if (typeof to.meta.permission === 'string'
      && !session.hasPermission(to.meta.permission)) {
    return {
      path: '/403',
      query: {
        reason: 'permission',
        permission: to.meta.permission,
        redirect: to.fullPath
      }
    }
  }
  return true
})

export default router
