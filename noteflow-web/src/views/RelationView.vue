<template>
  <section class="max-w-2xl mx-auto space-y-5">
    <!-- 顶部导航条：精致返回主页胶囊 + 关注/粉丝分段切换 -->
    <div class="flex flex-wrap items-center justify-between gap-3">
      <button
        type="button"
        class="group inline-flex items-center gap-1.5 pl-3 pr-4 py-2 rounded-full text-[13px] font-medium cursor-pointer transition-all border shadow-[0_2px_8px_-4px_rgba(35,31,29,0.12)] hover:bg-[var(--nf-surface-subtle)] active:scale-[0.98]"
        style="background-color: var(--nf-surface); border-color: var(--nf-border); color: var(--nf-ink);"
        @click="backToProfile"
      >
        <ArrowLeft class="w-4 h-4 transition-transform duration-150 group-hover:-translate-x-0.5" style="color: var(--nf-ink-secondary);" />
        <span>返回主页</span>
      </button>

      <div class="inline-flex items-center gap-1 p-1 rounded-full" style="background-color: var(--nf-surface-subtle);">
        <button
          type="button"
          class="px-5 py-1.5 rounded-full text-[13px] cursor-pointer transition-all"
          :class="activeTab === 'following' ? 'font-semibold shadow-xs' : 'hover:text-[var(--nf-ink)]'"
          :style="tabStyle(activeTab === 'following')"
          @click="switchTab('following')"
        >
          关注
          <span v-if="followingTotal > 0" class="ml-1 tabular-nums text-[12px]" style="opacity: 0.72;">{{ followingTotal }}</span>
        </button>
        <button
          type="button"
          class="px-5 py-1.5 rounded-full text-[13px] cursor-pointer transition-all"
          :class="activeTab === 'fans' ? 'font-semibold shadow-xs' : 'hover:text-[var(--nf-ink)]'"
          :style="tabStyle(activeTab === 'fans')"
          @click="switchTab('fans')"
        >
          粉丝
          <span v-if="fansTotal > 0" class="ml-1 tabular-nums text-[12px]" style="opacity: 0.72;">{{ fansTotal }}</span>
        </button>
      </div>
    </div>

    <!-- 无 userId 兜底提示 -->
    <EmptyState
      v-if="!targetUserId"
      title="未指定要查看的用户"
      description="请先登录账号，或从创作者主页进入查看关注与粉丝列表。"
    />

    <!-- ================= 关注列表 ================= -->
    <template v-else-if="activeTab === 'following'">
      <div v-if="loading && followingList.length === 0" class="py-12 text-center text-xs" style="color: var(--nf-ink-muted);">
        正在加载关注列表...
      </div>

      <div v-else-if="followingList.length > 0" class="space-y-4">
        <div
          class="rounded-[24px] divide-y overflow-hidden"
          style="background-color: var(--nf-surface); border: 1px solid var(--nf-border);"
        >
          <div
            v-for="item in followingList"
            :key="item.userId"
            class="p-4 sm:p-5 flex items-center justify-between gap-4 hover:bg-[var(--nf-canvas)] transition-colors"
          >
            <button
              type="button"
              class="flex items-center gap-3.5 min-w-0 text-left flex-1 cursor-pointer"
              @click="goProfile(item.userId)"
            >
              <UserAvatar :src="item.avatar" :name="item.nickname || '用户'" :size="44" />
              <div class="min-w-0">
                <div class="text-sm font-semibold truncate">{{ item.nickname || 'NoteFlow 用户' }}</div>
                <div class="text-xs truncate mt-0.5" style="color: var(--nf-ink-muted);">
                  {{ item.introduction || '暂无个人简介' }}
                </div>
              </div>
            </button>

            <button
              v-if="item.userId !== authStore.currentUserId"
              type="button"
              :disabled="busyIds.has(item.userId)"
              class="px-4 py-1.5 rounded-full text-xs font-semibold shrink-0 cursor-pointer transition-colors"
              :class="isFollowed(item.userId, true) ? 'nf-btn-subtle' : 'nf-btn-brand'"
              @click="toggleRelation(item.userId, true)"
            >
              {{ isFollowed(item.userId, true) ? '已关注' : '关注' }}
            </button>
          </div>
        </div>

        <div v-if="followingPage < followingTotalPage" class="text-center">
          <button
            type="button"
            :disabled="loading"
            class="px-6 py-2 rounded-full text-xs font-medium nf-btn-subtle cursor-pointer"
            @click="loadMoreFollowing"
          >
            {{ loading ? '加载中...' : '加载更多' }}
          </button>
        </div>
      </div>

      <EmptyState
        v-else
        title="还没有关注任何人"
        description="去发现页浏览灵感，关注你喜欢的创作者吧。"
      />
    </template>

    <!-- ================= 粉丝列表 ================= -->
    <template v-else>
      <div v-if="loading && fansList.length === 0" class="py-12 text-center text-xs" style="color: var(--nf-ink-muted);">
        正在加载粉丝列表...
      </div>

      <div v-else-if="fansList.length > 0" class="space-y-4">
        <div
          class="rounded-[24px] divide-y overflow-hidden"
          style="background-color: var(--nf-surface); border: 1px solid var(--nf-border);"
        >
          <div
            v-for="item in fansList"
            :key="item.userId"
            class="p-4 sm:p-5 flex items-center justify-between gap-4 hover:bg-[var(--nf-canvas)] transition-colors"
          >
            <button
              type="button"
              class="flex items-center gap-3.5 min-w-0 text-left flex-1 cursor-pointer"
              @click="goProfile(item.userId)"
            >
              <UserAvatar :src="item.avatar" :name="item.nickname || '用户'" :size="44" />
              <div class="min-w-0">
                <div class="text-sm font-semibold truncate">{{ item.nickname || 'NoteFlow 用户' }}</div>
                <div class="text-xs flex items-center gap-3 mt-0.5" style="color: var(--nf-ink-muted);">
                  <span>粉丝 {{ item.fansTotal ?? 0 }}</span>
                  <span>笔记 {{ item.noteTotal ?? 0 }}</span>
                </div>
              </div>
            </button>

            <button
              v-if="item.userId !== authStore.currentUserId"
              type="button"
              :disabled="busyIds.has(item.userId)"
              class="px-4 py-1.5 rounded-full text-xs font-semibold shrink-0 cursor-pointer transition-colors"
              :class="isFollowed(item.userId, false) ? 'nf-btn-subtle' : 'nf-btn-brand'"
              @click="toggleRelation(item.userId, false)"
            >
              {{ isFollowed(item.userId, false) ? '已关注' : '回关' }}
            </button>
          </div>
        </div>

        <div v-if="fansPage < fansTotalPage" class="text-center">
          <button
            type="button"
            :disabled="loading"
            class="px-6 py-2 rounded-full text-xs font-medium nf-btn-subtle cursor-pointer"
            @click="loadMoreFans"
          >
            {{ loading ? '加载中...' : '加载更多' }}
          </button>
        </div>
      </div>

      <EmptyState
        v-else
        title="暂时还没有粉丝"
        description="持续分享优质笔记，很快就会吸引志同道合的朋友关注。"
      />
    </template>
  </section>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft } from 'lucide-vue-next'
import type { EntityId } from '@/types/common'
import type { FansUserItem, FollowingUserItem } from '@/types/relation'
import { followUser, getFansList, getFollowingList, unfollowUser } from '@/api/relation'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import UserAvatar from '@/components/common/UserAvatar.vue'
import EmptyState from '@/components/common/EmptyState.vue'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const toastStore = useToastStore()

const activeTab = ref<'following' | 'fans'>(route.query.tab === 'fans' ? 'fans' : 'following')
const loading = ref(false)

const followingList = ref<FollowingUserItem[]>([])
const followingPage = ref(1)
const followingTotalPage = ref(1)
const followingTotal = ref(0)

const fansList = ref<FansUserItem[]>([])
const fansPage = ref(1)
const fansTotalPage = ref(1)
const fansTotal = ref(0)

// 本地关系状态覆盖与防连点锁
const followStateMap = reactive<Record<string, boolean>>({})
const busyIds = reactive(new Set<string>())

const targetUserId = computed<EntityId>(() => {
  const paramId = typeof route.params.userId === 'string' ? route.params.userId : ''
  return paramId || authStore.currentUserId || ''
})

function tabStyle(active: boolean) {
  return active
    ? { backgroundColor: 'var(--nf-surface)', color: 'var(--nf-ink)' }
    : { backgroundColor: 'transparent', color: 'var(--nf-ink-secondary)' }
}

function isFollowed(userId: EntityId, defaultVal: boolean): boolean {
  if (userId in followStateMap) return followStateMap[userId]
  return defaultVal
}

async function fetchFollowing(page: number, append: boolean) {
  if (!targetUserId.value) return
  loading.value = true
  try {
    const res = await getFollowingList(targetUserId.value, page)
    const rows = res.data || []
    followingList.value = append ? [...followingList.value, ...rows] : rows
    followingPage.value = res.pageNo || page
    followingTotalPage.value = res.totalPage || 1
    followingTotal.value = res.totalCount || rows.length
  } finally {
    loading.value = false
  }
}

async function fetchFans(page: number, append: boolean) {
  if (!targetUserId.value) return
  loading.value = true
  try {
    const res = await getFansList(targetUserId.value, page)
    const rows = res.data || []
    fansList.value = append ? [...fansList.value, ...rows] : rows
    fansPage.value = res.pageNo || page
    fansTotalPage.value = res.totalPage || 1
    fansTotal.value = res.totalCount || rows.length
  } finally {
    loading.value = false
  }
}

function switchTab(tab: 'following' | 'fans') {
  activeTab.value = tab
  void router.replace({
    name: 'relations',
    params: targetUserId.value ? { userId: targetUserId.value } : {},
    query: { tab },
  })
}

function loadMoreFollowing() {
  if (loading.value || followingPage.value >= followingTotalPage.value) return
  void fetchFollowing(followingPage.value + 1, true)
}

function loadMoreFans() {
  if (loading.value || fansPage.value >= fansTotalPage.value) return
  void fetchFans(fansPage.value + 1, true)
}

async function toggleRelation(userId: EntityId, defaultFollowed: boolean) {
  if (busyIds.has(userId)) return
  if (
    !authStore.requireLogin('登录后即可管理关注关系', () => {
      void toggleRelation(userId, defaultFollowed)
    })
  ) {
    return
  }

  const prev = isFollowed(userId, defaultFollowed)
  busyIds.add(userId)
  followStateMap[userId] = !prev

  try {
    if (prev) {
      await unfollowUser(userId)
      toastStore.show('已取消关注')
    } else {
      await followUser(userId)
      toastStore.show('关注成功', 'success')
    }
  } catch {
    followStateMap[userId] = prev
  } finally {
    busyIds.delete(userId)
  }
}

function goProfile(userId: EntityId) {
  void router.push({ name: 'profile', params: { userId } })
}

function backToProfile() {
  void router.push({
    name: 'profile',
    params: targetUserId.value ? { userId: targetUserId.value } : {},
  })
}

watch(
  () => route.query.tab,
  (tab) => {
    activeTab.value = tab === 'fans' ? 'fans' : 'following'
  },
)

watch(
  () => [targetUserId.value, activeTab.value] as const,
  ([uid, tab]) => {
    if (!uid) return
    if (tab === 'following') {
      void fetchFollowing(1, false)
    } else {
      void fetchFans(1, false)
    }
  },
  { immediate: true },
)
</script>
