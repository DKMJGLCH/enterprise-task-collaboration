import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { loginApi, logoutApi, meApi } from '@/api/auth'
import { TOKEN_KEY } from '@/api/http'
import type { LoginResponse, UserProfile } from '@/types'

export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem(TOKEN_KEY) || '')
  const user = ref<UserProfile | null>(null)
  const loading = ref(false)
  const initialized = ref(false)
  let pendingLoad: Promise<boolean> | null = null

  const isAuthenticated = computed(() => Boolean(token.value))
  const displayName = computed(() => user.value?.realName || user.value?.username || '访客')
  const primaryRole = computed(() => user.value?.roleNames?.[0] || '团队成员')
  const permissions = computed(() => user.value?.permissions || [])
  const roles = computed(() => user.value?.roles || [])

  function persistToken(value: string) {
    token.value = value
    if (value) localStorage.setItem(TOKEN_KEY, value)
    else localStorage.removeItem(TOKEN_KEY)
  }

  async function login(payload: { username: string; password: string }): Promise<LoginResponse> {
    loading.value = true
    try {
      const result = await loginApi(payload)
      persistToken(result.token)
      user.value = result.user
      initialized.value = true
      return result
    } finally {
      loading.value = false
    }
  }

  async function fetchMe(): Promise<UserProfile> {
    const profile = await meApi()
    user.value = profile
    initialized.value = true
    return profile
  }

  async function ensureLoaded(): Promise<boolean> {
    if (!token.value) return false
    if (user.value) return true
    if (pendingLoad) return pendingLoad
    pendingLoad = (async () => {
      try {
        await fetchMe()
        return true
      } catch {
        clear()
        return false
      } finally {
        pendingLoad = null
      }
    })()
    return pendingLoad
  }

  async function logout(callServer = true) {
    try {
      if (callServer && token.value) await logoutApi()
    } catch {
      // 本地状态必须清理，即使服务端退出失败
    } finally {
      clear()
    }
  }

  function clear() {
    persistToken('')
    user.value = null
    initialized.value = true
  }

  function hasPermission(permission?: string | string[] | null): boolean {
    if (!permission) return true
    if (!user.value) return false
    const list = Array.isArray(permission) ? permission : [permission]
    return list.every((item) => permissions.value.includes(item))
  }

  function hasAnyPermission(list: string[]): boolean {
    return list.some((item) => permissions.value.includes(item))
  }

  function hasRole(code: string): boolean {
    return roles.value.includes(code)
  }

  return {
    token,
    user,
    loading,
    initialized,
    isAuthenticated,
    displayName,
    primaryRole,
    permissions,
    roles,
    login,
    fetchMe,
    ensureLoaded,
    logout,
    clear,
    hasPermission,
    hasAnyPermission,
    hasRole,
  }
})
