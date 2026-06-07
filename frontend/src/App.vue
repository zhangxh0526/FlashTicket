<script setup lang="ts">
import { computed, onMounted, onUnmounted, type Component } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import { ClipboardList, LogOut, Shield, Ticket, TrainFront, UserCircle } from 'lucide-vue-next'

import { AUTH_EXPIRED_EVENT, type AuthExpiredDetail } from './services/api'
import { useAuthStore } from './stores/auth'

interface NavItem {
  to: string
  label: string
  icon: Component
  adminOnly?: boolean
}

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const sectionTitle = computed(() => String(route.meta.title ?? 'FlashTicket'))
const roleLabel = computed(() => (auth.isAuthenticated ? auth.role || 'USER' : 'SIGNED OUT'))
const navItems = computed<NavItem[]>(() => {
  if (!auth.isAuthenticated) {
    return []
  }

  return [
    { to: '/trips', label: 'Trips', icon: TrainFront },
    { to: '/orders', label: 'Orders', icon: ClipboardList },
    { to: '/admin/trips', label: 'Admin', icon: Shield, adminOnly: true },
  ].filter((item) => !item.adminOnly || auth.isAdmin)
})

onMounted(() => {
  window.addEventListener(AUTH_EXPIRED_EVENT, handleAuthExpired)
})

onUnmounted(() => {
  window.removeEventListener(AUTH_EXPIRED_EVENT, handleAuthExpired)
})

function logout(): void {
  auth.logout()
  router.push({ name: 'login' })
}

function handleAuthExpired(event: Event): void {
  const detail = (event as CustomEvent<AuthExpiredDetail>).detail
  const currentRoute = router.currentRoute.value

  auth.logout()

  if (currentRoute.name !== 'login') {
    void router.push({
      name: 'login',
      query: {
        redirect: currentRoute.fullPath,
        session: detail?.status === 403 ? 'forbidden' : 'expired',
      },
    })
  }
}
</script>

<template>
  <div class="app-shell">
    <aside class="side-rail" aria-label="Primary">
      <RouterLink class="brand-mark" to="/trips" aria-label="FlashTicket trips">
        <Ticket :size="20" aria-hidden="true" />
        <span>FlashTicket</span>
      </RouterLink>

      <nav class="rail-nav" aria-label="Workspace">
        <RouterLink
          v-for="item in navItems"
          :key="item.to"
          class="rail-link"
          :to="item.to"
        >
          <component :is="item.icon" :size="17" aria-hidden="true" />
          <span>{{ item.label }}</span>
        </RouterLink>
      </nav>

      <div class="rail-footer">
        <div class="operator-chip">
          <UserCircle :size="17" aria-hidden="true" />
          <span>{{ roleLabel }}</span>
        </div>
        <button
          v-if="auth.isAuthenticated"
          class="icon-button"
          type="button"
          title="Sign out"
          aria-label="Sign out"
          @click="logout"
        >
          <LogOut :size="17" aria-hidden="true" />
        </button>
      </div>
    </aside>

    <main class="main-shell">
      <header class="top-bar">
        <div>
          <p class="eyebrow">Railway ticket operations</p>
          <h1>{{ sectionTitle }}</h1>
        </div>
        <div class="status-cluster" aria-label="System status">
          <span class="status-pill status-ok">
            <span class="status-dot" aria-hidden="true"></span>
            API base ready
          </span>
          <span class="status-pill">{{ roleLabel }}</span>
        </div>
      </header>

      <RouterView v-slot="{ Component: RouteComponent }">
        <Transition name="route-fade" mode="out-in">
          <component :is="RouteComponent" />
        </Transition>
      </RouterView>
    </main>
  </div>
</template>
