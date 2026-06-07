import { createRouter, createWebHistory } from 'vue-router'

import { useAuthStore } from './stores/auth'
import AdminTripsView from './views/AdminTripsView.vue'
import LoginView from './views/LoginView.vue'
import OrdersView from './views/OrdersView.vue'
import TripsView from './views/TripsView.vue'

declare module 'vue-router' {
  interface RouteMeta {
    requiresAuth?: boolean
    requiresAdmin?: boolean
    title?: string
  }
}

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      redirect: '/trips',
    },
    {
      path: '/login',
      name: 'login',
      component: LoginView,
      meta: { title: 'Access' },
    },
    {
      path: '/trips',
      name: 'trips',
      component: TripsView,
      meta: { requiresAuth: true, title: 'Trips' },
    },
    {
      path: '/orders',
      name: 'orders',
      component: OrdersView,
      meta: { requiresAuth: true, title: 'Orders' },
    },
    {
      path: '/admin/trips',
      name: 'admin-trips',
      component: AdminTripsView,
      meta: { requiresAuth: true, requiresAdmin: true, title: 'Admin Trips' },
    },
  ],
})

router.beforeEach((to) => {
  const auth = useAuthStore()

  if (to.meta.requiresAuth && !auth.isAuthenticated) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  if (to.meta.requiresAdmin && !auth.isAdmin) {
    return { name: 'trips' }
  }

  if (to.name === 'login' && auth.isAuthenticated) {
    return { name: 'trips' }
  }

  return true
})

export default router
