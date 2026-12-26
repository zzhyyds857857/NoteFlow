import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import type { EntityId } from '@/types/common'
import type { UserProfile } from '@/types/user'
import { logoutAccount } from '@/api/auth'
import { getUserProfile } from '@/api/user'
import { searchUsers } from '@/api/search'

const TOKEN_STORAGE_KEY = 'noteflow_token'
const PROFILE_STORAGE_KEY = 'noteflow_profile'

function loadStoredProfile(): UserProfile | null {
  try {
    const raw = localStorage.getItem(PROFILE_STORAGE_KEY)
    return raw ? (JSON.parse(raw) as UserProfile) : null
  } catch {
    return null
  }
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref<string>(localStorage.getItem(TOKEN_STORAGE_KEY) || '')
  const profile = ref<UserProfile | null>(loadStoredProfile())

  // 全局登录弹窗控制与登录后回调
  const authModalOpen = ref(false)
  const authModalTip = ref('')
  let pendingAction: (() => void) | null = null

  const isLoggedIn = computed(() => Boolean(token.value))
  const currentUserId = computed<EntityId>(() => profile.value?.userId || '')

  function setToken(nextToken: string) {
    token.value = nextToken
    if (nextToken) {
      localStorage.setItem(TOKEN_STORAGE_KEY, nextToken)
    } else {
      localStorage.removeItem(TOKEN_STORAGE_KEY)
    }
  }

  function setProfile(nextProfile: UserProfile | null) {
    profile.value = nextProfile
    if (nextProfile) {
      localStorage.setItem(PROFILE_STORAGE_KEY, JSON.stringify(nextProfile))
    } else {
      localStorage.removeItem(PROFILE_STORAGE_KEY)
    }
  }

  /**
   * 拉取当前登录用户主页资料。
   * 兼容后端 UserServiceImpl.findUserProfile 在 DB 回源分支可能漏返回 userId 的情况：
   * 若响应未带 userId 但带 noteflowId，则静默通过用户搜索接口反查精确匹配项补齐 userId。
   */
  async function fetchCurrentProfile(silent = false): Promise<UserProfile | null> {
    if (!token.value) return null
    try {
      const data = await getUserProfile(null, {
        silentError: silent,
        silentAuth: silent,
      })

      let resolvedUserId = data.userId || profile.value?.userId || null

      if (!resolvedUserId && data.noteflowId) {
        try {
          const searchRes = await searchUsers(
            { keyword: data.noteflowId, pageNo: 1 },
            { silentError: true },
          )
          const matched = (searchRes.data || []).find(
            (u) => u.noteflowId === data.noteflowId,
          )
          if (matched?.userId) {
            resolvedUserId = matched.userId
          }
        } catch {
          // ES 未就绪时忽略反查错误，保留其余资料展示
        }
      }

      const merged: UserProfile = {
        ...data,
        userId: resolvedUserId,
      }
      setProfile(merged)
      return merged
    } catch {
      return null
    }
  }

  function openAuthModal(tip = '', onSuccess?: () => void) {
    authModalTip.value = tip
    pendingAction = onSuccess || null
    authModalOpen.value = true
  }

  function closeAuthModal() {
    authModalOpen.value = false
    authModalTip.value = ''
    pendingAction = null
  }

  async function completeLogin(nextToken: string) {
    setToken(nextToken)
    await fetchCurrentProfile(true)
    const callback = pendingAction
    closeAuthModal()
    if (callback) {
      callback()
    }
  }

  /**
   * 前置登录守卫：
   * - 已登录：直接返回 true，由调用方继续执行后续逻辑（不触发 onAfterLogin，避免递归）
   * - 未登录：唤起登录弹窗并暂存 onAfterLogin，登录成功后自动续行，同时本次返回 false
   */
  function requireLogin(tip: string, onAfterLogin?: () => void): boolean {
    if (isLoggedIn.value) {
      return true
    }
    openAuthModal(tip, onAfterLogin)
    return false
  }

  function clearSession() {
    setToken('')
    setProfile(null)
  }

  async function logout() {
    if (token.value) {
      try {
        await logoutAccount()
      } catch {
        // 登出接口失败不影响本地清理登录态
      }
    }
    clearSession()
  }

  return {
    token,
    profile,
    isLoggedIn,
    currentUserId,
    authModalOpen,
    authModalTip,
    setToken,
    setProfile,
    fetchCurrentProfile,
    openAuthModal,
    closeAuthModal,
    completeLogin,
    requireLogin,
    clearSession,
    logout,
  }
})
