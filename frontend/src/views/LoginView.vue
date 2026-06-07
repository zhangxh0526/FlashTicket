<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { LoaderCircle, LogIn, UserPlus } from 'lucide-vue-next'

import { getErrorMessage } from '../services/api'
import { useAuthStore } from '../stores/auth'

type AuthMode = 'login' | 'register'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const mode = ref<AuthMode>('login')
const username = ref('')
const password = ref('')
const error = ref('')
const loading = ref(false)

const modeLabel = computed(() => (mode.value === 'login' ? 'Sign in' : 'Create account'))
const sessionMessage = computed(() => {
  if (route.query.session === 'forbidden') {
    return 'Access denied. Sign in with an authorized account.'
  }

  if (route.query.session === 'expired') {
    return 'Session expired. Sign in again.'
  }

  return ''
})
const displayedError = computed(() => error.value || sessionMessage.value)
const submitDisabled = computed(
  () => loading.value || username.value.trim().length === 0 || password.value.length === 0,
)

function setMode(nextMode: AuthMode): void {
  mode.value = nextMode
  error.value = ''
}

async function submit(): Promise<void> {
  if (submitDisabled.value) {
    return
  }

  loading.value = true
  error.value = ''

  try {
    if (mode.value === 'login') {
      await auth.login(username.value.trim(), password.value)
    } else {
      await auth.register(username.value.trim(), password.value)
    }

    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/trips'
    await router.push(redirect)
  } catch (caughtError) {
    error.value = getErrorMessage(caughtError)
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <section class="workspace narrow-workspace" aria-labelledby="login-title">
    <div class="workspace-heading">
      <div>
        <p class="eyebrow">Operator access</p>
        <h2 id="login-title">Use a ticket console account</h2>
      </div>
    </div>

    <form class="form-panel" @submit.prevent="submit">
      <div class="segmented-control" aria-label="Authentication mode">
        <button
          type="button"
          :class="{ active: mode === 'login' }"
          :aria-pressed="mode === 'login'"
          @click="setMode('login')"
        >
          <LogIn :size="16" aria-hidden="true" />
          Login
        </button>
        <button
          type="button"
          :class="{ active: mode === 'register' }"
          :aria-pressed="mode === 'register'"
          @click="setMode('register')"
        >
          <UserPlus :size="16" aria-hidden="true" />
          Register
        </button>
      </div>

      <label class="field">
        <span>Username</span>
        <input v-model="username" name="username" autocomplete="username" required />
      </label>

      <label class="field">
        <span>Password</span>
        <input
          v-model="password"
          name="password"
          type="password"
          :autocomplete="mode === 'login' ? 'current-password' : 'new-password'"
          required
        />
      </label>

      <p v-if="mode === 'register'" class="field-hint">Registration requires 3+ username characters and 6+ password characters.</p>
      <p v-if="displayedError" class="alert error-alert" role="alert">{{ displayedError }}</p>

      <button class="primary-button full-width" type="submit" :disabled="submitDisabled">
        <LoaderCircle v-if="loading" class="spin" :size="16" aria-hidden="true" />
        <LogIn v-else-if="mode === 'login'" :size="16" aria-hidden="true" />
        <UserPlus v-else :size="16" aria-hidden="true" />
        {{ loading ? 'Working...' : modeLabel }}
      </button>
    </form>
  </section>
</template>
