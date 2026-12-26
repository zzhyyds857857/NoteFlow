<template>
  <div class="min-h-screen" style="background-color: var(--nf-canvas); color: var(--nf-ink);">
    <div class="max-w-[1440px] mx-auto flex min-h-screen">
      <!-- 左侧极简留白导航栏（去边框透明感 + 全圆角胶囊项） -->
      <aside class="hidden lg:flex flex-col justify-between w-[232px] shrink-0 sticky top-0 h-screen px-4 py-6">
        <div>
          <!-- NoteFlow 几何品牌标 -->
          <RouterLink to="/discover" class="flex items-center gap-2.5 px-3 mb-8 group">
            <div
              class="w-9 h-9 rounded-2xl flex items-center justify-center shadow-xs transition-transform duration-200 group-hover:scale-105"
              style="background-color: var(--nf-brand);"
            >
              <svg
                class="w-4 h-4 text-white"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                stroke-width="2.3"
                stroke-linecap="round"
              >
                <path d="M5 7h9M5 12h14M5 17h7" />
                <circle cx="18" cy="7" r="2.2" fill="currentColor" stroke="none" />
              </svg>
            </div>
            <div>
              <div class="text-[17px] font-bold tracking-tight leading-none">NoteFlow</div>
              <div class="text-[11px] mt-1" style="color: var(--nf-ink-muted);">轻盈记录与发现</div>
            </div>
          </RouterLink>

          <!-- 主导航胶囊 -->
          <nav class="space-y-1.5">
            <RouterLink
              to="/discover"
              class="w-full flex items-center gap-3.5 px-4 py-3 rounded-full text-[15px] transition-colors"
              :style="navStyle(route.name === 'discover')"
            >
              <Compass class="w-5 h-5" />
              <span>发现</span>
            </RouterLink>

            <button
              type="button"
              class="w-full flex items-center gap-3.5 px-4 py-3 rounded-full text-[15px] cursor-pointer transition-colors text-left"
              :style="navStyle(route.name === 'publish')"
              @click="goPublish"
            >
              <PlusSquare class="w-5 h-5" />
              <span>发布</span>
            </button>

            <button
              type="button"
              class="w-full flex items-center gap-3.5 px-4 py-3 rounded-full text-[15px] cursor-pointer transition-colors text-left"
              :style="navStyle(isOwnProfileRoute)"
              @click="goMyProfile"
            >
              <User class="w-5 h-5" />
              <span>我</span>
            </button>

            <button
              type="button"
              class="w-full flex items-center gap-3.5 px-4 py-3 rounded-full text-[15px] cursor-pointer transition-colors text-left"
              :style="navStyle(route.name === 'relations')"
              @click="goMyRelations"
            >
              <Users class="w-5 h-5" />
              <span>关注与粉丝</span>
            </button>
          </nav>

          <div class="mt-6 px-1">
            <button
              type="button"
              class="w-full py-2.5 rounded-full text-sm font-semibold nf-btn-brand cursor-pointer"
              @click="goPublish"
            >
              + 创作新笔记
            </button>
          </div>
        </div>

        <!-- 底部账号卡 -->
        <div class="pt-4">
          <div
            v-if="authStore.isLoggedIn"
            class="flex items-center gap-2.5 p-2 rounded-full transition-colors"
            style="background-color: var(--nf-surface-subtle);"
          >
            <button
              type="button"
              class="flex items-center gap-2.5 min-w-0 flex-1 text-left cursor-pointer"
              @click="goMyProfile"
            >
              <UserAvatar
                :src="authStore.profile?.avatar"
                :name="authStore.profile?.nickname || '用户'"
                :size="36"
              />
              <div class="min-w-0 flex-1">
                <div class="text-xs font-semibold truncate">
                  {{ authStore.profile?.nickname || '已登录用户' }}
                </div>
                <div class="text-[11px] truncate" style="color: var(--nf-ink-muted);">
                  {{ authStore.profile?.noteflowId ? `@${authStore.profile.noteflowId}` : '查看个人主页' }}
                </div>
              </div>
            </button>
            <button
              type="button"
              class="w-8 h-8 rounded-full flex items-center justify-center shrink-0 cursor-pointer hover:bg-[var(--nf-surface)] transition-colors"
              style="color: var(--nf-ink-secondary);"
              title="退出登录"
              @click="handleLogout"
            >
              <LogOut class="w-4 h-4" />
            </button>
          </div>

          <button
            v-else
            type="button"
            class="w-full py-2.5 px-4 rounded-full text-xs font-semibold nf-btn-subtle cursor-pointer flex items-center justify-center gap-2"
            @click="authStore.openAuthModal()"
          >
            <LogIn class="w-4 h-4" />
            <span>登录 / 注册账号</span>
          </button>
        </div>
      </aside>

      <!-- 右侧主内容区 -->
      <div class="flex-1 min-w-0 flex flex-col">
        <!-- 顶部悬浮居中燕麦米胶囊搜索栏（无硬边框） -->
        <header
          class="sticky top-0 z-30 backdrop-blur-xl px-4 sm:px-6 py-3.5"
          style="background-color: color-mix(in srgb, var(--nf-canvas) 92%, transparent);"
        >
          <div class="max-w-5xl mx-auto flex items-center justify-between gap-3">
            <!-- 移动端品牌缩略 -->
            <RouterLink to="/discover" class="flex lg:hidden items-center gap-2 shrink-0">
              <div
                class="w-8 h-8 rounded-xl flex items-center justify-center"
                style="background-color: var(--nf-brand);"
              >
                <svg
                  class="w-4 h-4 text-white"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2.3"
                  stroke-linecap="round"
                >
                  <path d="M5 7h9M5 12h14M5 17h7" />
                  <circle cx="18" cy="7" r="2.2" fill="currentColor" stroke="none" />
                </svg>
              </div>
              <span class="text-sm font-bold hidden sm:inline">NoteFlow</span>
            </RouterLink>

            <!-- 居中燕麦米胶囊搜索框 -->
            <form class="flex-1 max-w-xl mx-auto relative" @submit.prevent="submitSearch">
              <input
                v-model="searchKeyword"
                type="text"
                placeholder="搜索笔记标题、话题或创作者..."
                class="w-full pl-5 pr-20 py-2.5 rounded-full text-sm outline-none border border-transparent focus:border-[var(--nf-brand)] transition-colors"
                style="background-color: var(--nf-surface-subtle); color: var(--nf-ink);"
              />
              <button
                v-if="searchKeyword"
                type="button"
                class="absolute right-11 top-1/2 -translate-y-1/2 w-6 h-6 rounded-full flex items-center justify-center cursor-pointer hover:bg-[var(--nf-surface-hover)]"
                style="color: var(--nf-ink-muted);"
                aria-label="清空搜索词"
                @click="clearSearch"
              >
                <X class="w-3.5 h-3.5" />
              </button>
              <button
                type="submit"
                class="absolute right-2 top-1/2 -translate-y-1/2 w-8 h-8 rounded-full flex items-center justify-center cursor-pointer hover:bg-[var(--nf-surface-hover)] transition-colors"
                style="color: var(--nf-ink-secondary);"
                aria-label="执行搜索"
              >
                <Search class="w-4 h-4" />
              </button>
            </form>

            <!-- 右侧快捷入口 -->
            <div class="flex items-center gap-2 shrink-0">
              <button
                v-if="!authStore.isLoggedIn"
                type="button"
                class="px-4 py-2 rounded-full text-xs font-semibold nf-btn-brand cursor-pointer"
                @click="authStore.openAuthModal()"
              >
                登录
              </button>
              <button
                v-else
                type="button"
                class="lg:hidden flex items-center gap-2 cursor-pointer"
                @click="goMyProfile"
              >
                <UserAvatar
                  :src="authStore.profile?.avatar"
                  :name="authStore.profile?.nickname || '我'"
                  :size="32"
                />
              </button>
            </div>
          </div>
        </header>

        <!-- 路由主视图 -->
        <main class="flex-1 px-4 sm:px-6 pb-20 lg:pb-14 pt-2 max-w-6xl w-full mx-auto">
          <RouterView />
        </main>
      </div>
    </div>

    <!-- 移动端底部极简导航栏 -->
    <nav
      class="lg:hidden fixed bottom-0 inset-x-0 z-40 backdrop-blur-xl border-t px-6 py-2 flex items-center justify-around"
      style="background-color: color-mix(in srgb, var(--nf-surface) 92%, transparent); border-color: var(--nf-border);"
    >
      <RouterLink
        to="/discover"
        class="flex flex-col items-center gap-0.5 text-[11px]"
        :style="{ color: route.name === 'discover' ? 'var(--nf-ink)' : 'var(--nf-ink-muted)' }"
      >
        <Compass class="w-5 h-5" />
        <span>发现</span>
      </RouterLink>
      <button
        type="button"
        class="flex flex-col items-center gap-0.5 text-[11px] cursor-pointer"
        :style="{ color: route.name === 'publish' ? 'var(--nf-ink)' : 'var(--nf-ink-muted)' }"
        @click="goPublish"
      >
        <PlusSquare class="w-5 h-5" />
        <span>发布</span>
      </button>
      <button
        type="button"
        class="flex flex-col items-center gap-0.5 text-[11px] cursor-pointer"
        :style="{ color: isOwnProfileRoute ? 'var(--nf-ink)' : 'var(--nf-ink-muted)' }"
        @click="goMyProfile"
      >
        <User class="w-5 h-5" />
        <span>我</span>
      </button>
    </nav>

    <!-- 全局弹窗与轻提示 -->
    <AuthModal />
    <NoteDetailModal />
    <ToastHost />
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import { Compass, LogIn, LogOut, PlusSquare, Search, User, Users, X } from 'lucide-vue-next'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import UserAvatar from '@/components/common/UserAvatar.vue'
import ToastHost from '@/components/common/ToastHost.vue'
import AuthModal from '@/components/auth/AuthModal.vue'
import NoteDetailModal from '@/components/note/NoteDetailModal.vue'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const toastStore = useToastStore()

const searchKeyword = ref(typeof route.query.q === 'string' ? route.query.q : '')

watch(
  () => route.query.q,
  (val) => {
    searchKeyword.value = typeof val === 'string' ? val : ''
  },
)

const isOwnProfileRoute = computed(() => {
  if (route.name !== 'profile') return false
  const paramId = typeof route.params.userId === 'string' ? route.params.userId : ''
  return !paramId || (Boolean(authStore.currentUserId) && paramId === authStore.currentUserId)
})

function navStyle(active: boolean) {
  return active
    ? {
        backgroundColor: 'var(--nf-brand-soft)',
        color: 'var(--nf-brand-text)',
        fontWeight: '600',
      }
    : {
        color: 'var(--nf-ink-secondary)',
      }
}

function submitSearch() {
  const q = searchKeyword.value.trim()
  void router.push({
    name: 'discover',
    query: {
      ...route.query,
      q: q || undefined,
    },
  })
}

function clearSearch() {
  searchKeyword.value = ''
  if (route.name === 'discover') {
    const nextQuery = { ...route.query }
    delete nextQuery.q
    void router.push({ name: 'discover', query: nextQuery })
  }
}

function goPublish() {
  const target = () => {
    void router.push({ name: 'publish' })
  }
  if (!authStore.requireLogin('登录后即可发布图文或视频笔记', target)) return
  target()
}

function goMyProfile() {
  const target = () => {
    void router.push({
      name: 'profile',
      params: authStore.currentUserId ? { userId: authStore.currentUserId } : {},
    })
  }
  if (!authStore.requireLogin('登录后即可查看并管理你的个人主页', target)) return
  target()
}

function goMyRelations() {
  const target = () => {
    void router.push({
      name: 'relations',
      params: authStore.currentUserId ? { userId: authStore.currentUserId } : {},
    })
  }
  if (!authStore.requireLogin('登录后即可查看你的关注与粉丝列表', target)) return
  target()
}

async function handleLogout() {
  await authStore.logout()
  toastStore.show('已退出当前账号')
  if (route.name === 'publish') {
    void router.push({ name: 'discover' })
  }
}
</script>
