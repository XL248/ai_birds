import { createRouter, createWebHistory } from 'vue-router'
import { useSessionStore } from './stores/session.js'

const HomePage = () => import('./pages/HomePage.vue')
const BirdCatalogPage = () => import('./pages/BirdCatalogPage.vue')
const RandomBirdPage = () => import('./pages/RandomBirdPage.vue')
const CommunityPage = () => import('./pages/CommunityPage.vue')
const ProfilePage = () => import('./pages/ProfilePage.vue')
const AdminRbacPage = () => import('./pages/AdminRbacPage.vue')
const AdminCatalogPage = () => import('./pages/AdminCatalogPage.vue')
const ForbiddenPage = () => import('./pages/ForbiddenPage.vue')

const router = createRouter({
  history: createWebHistory(),
  scrollBehavior() {
    return { top: 0 }
  },
  routes: [
    { path: '/', component: HomePage },
    { path: '/birds', component: BirdCatalogPage },
    { path: '/random', component: RandomBirdPage },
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
  // restore() 内部已吞掉失败：后端不可用或令牌失效时按未登录放行，避免守卫 reject 导致白屏
  if (!session.ready) await session.restore()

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
