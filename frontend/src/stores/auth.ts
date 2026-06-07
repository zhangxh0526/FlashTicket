import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

import { api, apiData, ROLE_STORAGE_KEY, TOKEN_STORAGE_KEY } from '../services/api'

export type Role = 'USER' | 'ADMIN' | ''

interface TokenResponse {
  token: string
  role: Role
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem(TOKEN_STORAGE_KEY) ?? '')
  const role = ref<Role>(readSavedRole())

  const isAuthenticated = computed(() => token.value.length > 0)
  const isAdmin = computed(() => role.value === 'ADMIN')

  async function login(username: string, password: string): Promise<void> {
    const response = await apiData<TokenResponse>(api.post('/auth/login', { username, password }))
    persistSession(response)
  }

  async function register(username: string, password: string): Promise<void> {
    const response = await apiData<TokenResponse>(api.post('/auth/register', { username, password }))
    persistSession(response)
  }

  function logout(): void {
    token.value = ''
    role.value = ''
    localStorage.removeItem(TOKEN_STORAGE_KEY)
    localStorage.removeItem(ROLE_STORAGE_KEY)
  }

  function persistSession(response: TokenResponse): void {
    token.value = response.token
    role.value = response.role
    localStorage.setItem(TOKEN_STORAGE_KEY, response.token)
    localStorage.setItem(ROLE_STORAGE_KEY, response.role)
  }

  return {
    token,
    role,
    isAuthenticated,
    isAdmin,
    login,
    register,
    logout,
  }
})

function readSavedRole(): Role {
  const savedRole = localStorage.getItem(ROLE_STORAGE_KEY)
  return savedRole === 'ADMIN' || savedRole === 'USER' ? savedRole : ''
}
