import { createRouter, createWebHistory } from 'vue-router'
import BirdCatalogPage from './pages/BirdCatalogPage.vue'
import CommunityPage from './pages/CommunityPage.vue'
import ProfilePage from './pages/ProfilePage.vue'
import AdminRbacPage from './pages/AdminRbacPage.vue'
import AdminCatalogPage from './pages/AdminCatalogPage.vue'
import ForbiddenPage from './pages/ForbiddenPage.vue'
import { useSessionStore } from './stores/session.js'

const router = createRouter({
  history: createWebHistory(),
  scrollBehavior() {
    return { top: 0 }
  },
  routes: [
    { path: '/', redirect: '/birds' },
    { path: '/birds', component: BirdCatalogPage },
    {
      path: '/birds/:slug',
      redirect: (to) => ({ path: '/birds', query: { species: to.params.slug } })
    },
    { path: '/me', component: ProfilePage, meta: { requiresAuth: true } },
    { path: '/community', component: CommunityPage },
    { path: '/diary', redirect: '/community?tab=diary' },
    { path: '/leaderboard', redirect: '/community?tab=leaderboard' },
    { path: '/profile', redirect: '/me' },
    {
      path: '/admin/rbac',
      component: AdminRbacPage,
      meta: { requiresAuth: true, permission: 'admin.rbac.manage' }
    },
    {
      path: '/admin/catalog',
      component: AdminCatalogPage,
      meta: { requiresAuth: true, permission: 'bird.catalog.manage' }
    },
    { path: '/403', component: ForbiddenPage },
    { path: '/:pathMatch(.*)*', redirect: '/birds' }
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
