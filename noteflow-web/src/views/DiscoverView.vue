<template>
  <section class="space-y-5">
    <!-- 顶部筛选胶囊工具条（仿小红书频道胶囊 + 统一筛选浮层面板） -->
    <div class="flex flex-wrap items-center justify-between gap-3">
      <!-- 左侧：发现流 / 笔记类型 / 找用户切换 -->
      <div class="flex items-center gap-1.5 overflow-x-auto no-scrollbar py-0.5">
        <button
          type="button"
          class="px-4 py-2 rounded-full text-[15px] cursor-pointer transition-colors whitespace-nowrap"
          :class="activeTab === 'note' && noteType === null ? '' : 'hover:bg-[var(--nf-surface-subtle)] hover:text-[var(--nf-ink)]'"
          :style="pillStyle(activeTab === 'note' && noteType === null)"
          @click="selectNoteType(null)"
        >
          全部笔记
        </button>
        <button
          type="button"
          class="px-4 py-2 rounded-full text-[15px] cursor-pointer transition-colors whitespace-nowrap"
          :class="activeTab === 'note' && noteType === 0 ? '' : 'hover:bg-[var(--nf-surface-subtle)] hover:text-[var(--nf-ink)]'"
          :style="pillStyle(activeTab === 'note' && noteType === 0)"
          @click="selectNoteType(0)"
        >
          图文
        </button>
        <button
          type="button"
          class="px-4 py-2 rounded-full text-[15px] cursor-pointer transition-colors whitespace-nowrap"
          :class="activeTab === 'note' && noteType === 1 ? '' : 'hover:bg-[var(--nf-surface-subtle)] hover:text-[var(--nf-ink)]'"
          :style="pillStyle(activeTab === 'note' && noteType === 1)"
          @click="selectNoteType(1)"
        >
          视频
        </button>
        <span class="w-px h-4 mx-1.5 shrink-0" style="background-color: var(--nf-border);" />
        <button
          type="button"
          class="px-4 py-2 rounded-full text-[15px] cursor-pointer transition-colors whitespace-nowrap"
          :class="activeTab === 'user' ? '' : 'hover:bg-[var(--nf-surface-subtle)] hover:text-[var(--nf-ink)]'"
          :style="pillStyle(activeTab === 'user')"
          @click="switchToUserTab"
        >
          创作者
        </button>
      </div>

      <!-- 右侧：仿小红书统一“筛选”胶囊按钮 + 分组浮层面板 -->
      <div v-if="activeTab === 'note'" ref="filterPopoverRef" class="relative shrink-0">
        <button
          type="button"
          class="inline-flex items-center gap-1.5 px-4 py-2 rounded-full text-[13px] font-medium cursor-pointer transition-all border"
          :style="
            filterPanelOpen || activeFilterCount > 0
              ? {
                  backgroundColor: 'var(--nf-brand)',
                  color: '#ffffff',
                  borderColor: 'var(--nf-brand)',
                }
              : {
                  backgroundColor: 'var(--nf-surface)',
                  color: 'var(--nf-ink-secondary)',
                  borderColor: 'var(--nf-border)',
                }
          "
          :aria-expanded="filterPanelOpen"
          aria-haspopup="true"
          @click="filterPanelOpen = !filterPanelOpen"
        >
          <SlidersHorizontal class="w-3.5 h-3.5" />
          <span>{{ filterTriggerLabel }}</span>
          <span
            v-if="activeFilterCount > 0"
            class="inline-flex items-center justify-center min-w-[16px] h-4 px-1 rounded-full text-[11px] font-semibold tabular-nums"
            style="background-color: rgba(255, 255, 255, 0.22); color: #ffffff;"
          >
            {{ activeFilterCount }}
          </span>
          <ChevronDown
            class="w-3.5 h-3.5 transition-transform duration-200"
            :class="filterPanelOpen ? 'rotate-180' : ''"
          />
        </button>

        <Transition
          enter-active-class="transition duration-160 ease-out"
          enter-from-class="opacity-0 -translate-y-1.5 scale-[0.98]"
          enter-to-class="opacity-100 translate-y-0 scale-100"
          leave-active-class="transition duration-120 ease-in"
          leave-from-class="opacity-100 translate-y-0 scale-100"
          leave-to-class="opacity-0 -translate-y-1 scale-[0.98]"
        >
          <div
            v-if="filterPanelOpen"
            class="absolute right-0 top-12 z-40 w-[320px] sm:w-[360px] rounded-[20px] p-5 border shadow-[0_18px_40px_-14px_rgba(35,31,29,0.18)] space-y-5"
            style="background-color: var(--nf-surface); border-color: var(--nf-border);"
          >
            <!-- 分组 1：排序依据 -->
            <div class="space-y-2.5">
              <div class="text-[12px] font-medium" style="color: var(--nf-ink-muted);">排序依据</div>
              <div class="flex flex-wrap gap-2">
                <button
                  v-for="opt in SORT_OPTIONS"
                  :key="opt.value"
                  type="button"
                  class="px-3.5 py-1.5 rounded-full text-[13px] cursor-pointer transition-colors"
                  :style="filterChipStyle(sortValue === opt.value)"
                  @click="selectSort(opt.value)"
                >
                  {{ opt.label }}
                </button>
              </div>
            </div>

            <!-- 分组 2：发布时间 -->
            <div class="space-y-2.5">
              <div class="text-[12px] font-medium" style="color: var(--nf-ink-muted);">发布时间</div>
              <div class="flex flex-wrap gap-2">
                <button
                  v-for="opt in TIME_OPTIONS"
                  :key="opt.value"
                  type="button"
                  class="px-3.5 py-1.5 rounded-full text-[13px] cursor-pointer transition-colors"
                  :style="filterChipStyle(timeRangeValue === opt.value)"
                  @click="selectTimeRange(opt.value)"
                >
                  {{ opt.label }}
                </button>
              </div>
            </div>

            <!-- 底部操作栏 -->
            <div
              class="pt-3 border-t flex items-center justify-between text-[12px]"
              style="border-color: var(--nf-border);"
            >
              <button
                type="button"
                class="nf-link-muted cursor-pointer disabled:opacity-40 disabled:cursor-not-allowed"
                :disabled="activeFilterCount === 0"
                @click="resetSortAndTime"
              >
                重置筛选
              </button>
              <button
                type="button"
                class="px-4 py-1.5 rounded-full text-[12px] font-medium nf-btn-subtle cursor-pointer"
                @click="filterPanelOpen = false"
              >
                收起
              </button>
            </div>
          </div>
        </Transition>
      </div>
    </div>

    <!-- 搜索词提示条 -->
    <div
      v-if="keyword"
      class="flex items-center justify-between gap-2 px-4 py-2.5 rounded-2xl text-[13px]"
      style="background-color: var(--nf-surface-subtle); color: var(--nf-ink-secondary);"
    >
      <span>
        当前搜索：<strong style="color: var(--nf-ink);">“{{ keyword }}”</strong>
        <template v-if="activeTab === 'note' && !loadingNotes"> · 共 {{ noteTotalCount }} 条笔记</template>
        <template v-else-if="activeTab === 'user' && !loadingUsers"> · 共 {{ userTotalCount }} 位创作者</template>
      </span>
      <button type="button" class="nf-link-subtle font-medium cursor-pointer" @click="resetAllFilters">
        清除搜索
      </button>
    </div>

    <!-- ================= Tab 1：笔记瀑布流 ================= -->
    <template v-if="activeTab === 'note'">
      <!-- 初始骨架屏 -->
      <div v-if="loadingNotes && notes.length === 0" class="nf-masonry">
        <div v-for="n in 8" :key="n" class="nf-note-card space-y-2.5 animate-pulse">
          <div
            class="rounded-2xl"
            :class="n % 2 === 0 ? 'aspect-[4/3]' : 'aspect-[4/5]'"
            style="background-color: var(--nf-surface-subtle);"
          />
          <div class="h-3.5 w-4/5 rounded-full" style="background-color: var(--nf-surface-subtle);" />
          <div class="h-3 w-1/2 rounded-full" style="background-color: var(--nf-surface-subtle);" />
        </div>
      </div>

      <!-- 笔记瀑布流画廊 -->
      <div v-else-if="notes.length > 0" class="space-y-6">
        <div class="nf-masonry">
          <NoteCard
            v-for="item in notes"
            :key="item.noteId"
            :note="item"
            @select="handleSelectNote"
          />
        </div>

        <div class="text-center pt-2">
          <button
            v-if="hasMoreNotes"
            type="button"
            :disabled="loadingNotes"
            class="px-6 py-2.5 rounded-full text-xs font-medium nf-btn-subtle cursor-pointer"
            @click="loadMoreNotes"
          >
            {{ loadingNotes ? '加载中...' : '加载更多灵感' }}
          </button>
          <p v-else class="text-xs" style="color: var(--nf-ink-muted);">
            — 已经浏览到最后一页 —
          </p>
        </div>
      </div>

      <!-- 空态 -->
      <EmptyState
        v-else
        :title="keyword ? '没有找到匹配的笔记' : '发现流暂时为空'"
        :description="
          keyword
            ? '试试更换关键词，或者放宽类型与时间筛选条件。'
            : '请确认后端网关与搜索服务已启动，或者成为第一个发布笔记的创作者。'
        "
      >
        <template #action>
          <button
            type="button"
            class="px-5 py-2 rounded-full text-xs font-semibold nf-btn-brand cursor-pointer"
            @click="keyword ? resetAllFilters() : reloadNotes()"
          >
            {{ keyword ? '查看全部发现' : '重新加载' }}
          </button>
        </template>
      </EmptyState>
    </template>

    <!-- ================= Tab 2：用户搜索结果 ================= -->
    <template v-else>
      <EmptyState
        v-if="!keyword"
        title="输入昵称或 NoteFlow 号搜索创作者"
        description="在顶部搜索框输入关键词并回车，即可按粉丝热度检索 NoteFlow 创作者。"
      />

      <div v-else-if="loadingUsers && users.length === 0" class="py-12 text-center text-xs" style="color: var(--nf-ink-muted);">
        正在检索创作者...
      </div>

      <div v-else-if="users.length > 0" class="max-w-3xl mx-auto space-y-4">
        <div
          class="rounded-[24px] divide-y overflow-hidden"
          style="background-color: var(--nf-surface); border: 1px solid var(--nf-border);"
        >
          <div
            v-for="user in users"
            :key="user.userId"
            class="p-4 sm:p-5 flex items-center justify-between gap-4 hover:bg-[var(--nf-canvas)] transition-colors"
          >
            <button
              type="button"
              class="flex items-center gap-3.5 min-w-0 text-left cursor-pointer flex-1"
              @click="goUserProfile(user.userId)"
            >
              <UserAvatar :src="user.avatar" :name="user.nickname" :size="46" />
              <div class="min-w-0 space-y-0.5">
                <div class="text-sm font-semibold truncate">
                  <HighlightText :text="user.nickname" :highlighted="user.highlightNickname" />
                </div>
                <div class="text-xs flex flex-wrap items-center gap-2" style="color: var(--nf-ink-muted);">
                  <span v-if="user.noteflowId">NoteFlow 号：{{ user.noteflowId }}</span>
                  <span>粉丝 {{ user.fansTotal ?? '0' }}</span>
                  <span>笔记 {{ user.noteTotal ?? 0 }}</span>
                </div>
              </div>
            </button>

            <button
              v-if="user.userId !== authStore.currentUserId"
              type="button"
              :disabled="followingBusy.has(user.userId)"
              class="px-4 py-1.5 rounded-full text-xs font-semibold shrink-0 cursor-pointer transition-colors"
              :class="followedSet.has(user.userId) ? 'nf-btn-subtle' : 'nf-btn-brand'"
              @click="toggleFollow(user.userId)"
            >
              {{ followedSet.has(user.userId) ? '已关注' : '关注' }}
            </button>
          </div>
        </div>

        <div class="text-center">
          <button
            v-if="hasMoreUsers"
            type="button"
            :disabled="loadingUsers"
            class="px-6 py-2 rounded-full text-xs font-medium nf-btn-subtle cursor-pointer"
            @click="loadMoreUsers"
          >
            {{ loadingUsers ? '加载中...' : '加载更多创作者' }}
          </button>
        </div>
      </div>

      <EmptyState
        v-else
        title="未找到匹配的创作者"
        description="可以检查昵称拼写或尝试输入更简短的关键词。"
      />
    </template>
  </section>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ChevronDown, SlidersHorizontal } from 'lucide-vue-next'
import type { EntityId } from '@/types/common'
import type { NoteCardModel } from '@/types/note'
import type { NoteSortType, NoteTypeFilter, PublishTimeRange, SearchUserItem } from '@/types/search'
import { searchNotes, searchUsers } from '@/api/search'
import { followUser, unfollowUser } from '@/api/relation'
import { useAuthStore } from '@/stores/auth'
import { useNoteModalStore } from '@/stores/noteModal'
import { useToastStore } from '@/stores/toast'
import { adjustCountText } from '@/utils/format'
import NoteCard from '@/components/note/NoteCard.vue'
import UserAvatar from '@/components/common/UserAvatar.vue'
import HighlightText from '@/components/common/HighlightText.vue'
import EmptyState from '@/components/common/EmptyState.vue'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const noteModalStore = useNoteModalStore()
const toastStore = useToastStore()

const activeTab = ref<'note' | 'user'>('note')
const noteType = ref<NoteTypeFilter>(null)
const sortValue = ref<'all' | '0' | '1' | '2' | '3'>('all')
const timeRangeValue = ref<'all' | '0' | '1' | '2'>('all')
const filterPanelOpen = ref(false)
const filterPopoverRef = ref<HTMLElement | null>(null)

const SORT_OPTIONS: Array<{ value: 'all' | '0' | '1' | '2' | '3'; label: string }> = [
  { value: 'all', label: '综合推荐' },
  { value: '0', label: '最新发布' },
  { value: '1', label: '最多点赞' },
  { value: '2', label: '最多评论' },
  { value: '3', label: '最多收藏' },
]

const TIME_OPTIONS: Array<{ value: 'all' | '0' | '1' | '2'; label: string }> = [
  { value: 'all', label: '不限' },
  { value: '0', label: '一天内' },
  { value: '1', label: '一周内' },
  { value: '2', label: '半年内' },
]

const activeFilterCount = computed(() => {
  let count = 0
  if (sortValue.value !== 'all') count += 1
  if (timeRangeValue.value !== 'all') count += 1
  return count
})

const filterTriggerLabel = computed(() => {
  if (activeFilterCount.value === 0) return '筛选'
  const parts: string[] = []
  if (sortValue.value !== 'all') {
    const found = SORT_OPTIONS.find((o) => o.value === sortValue.value)
    if (found) parts.push(found.label)
  }
  if (timeRangeValue.value !== 'all') {
    const found = TIME_OPTIONS.find((o) => o.value === timeRangeValue.value)
    if (found) parts.push(found.label)
  }
  return parts.join(' · ')
})

function filterChipStyle(active: boolean) {
  return active
    ? { backgroundColor: 'var(--nf-brand)', color: '#ffffff', fontWeight: '600' }
    : { backgroundColor: 'var(--nf-surface-subtle)', color: 'var(--nf-ink-secondary)' }
}

function selectSort(val: 'all' | '0' | '1' | '2' | '3') {
  if (sortValue.value === val) return
  sortValue.value = val
  reloadNotes()
}

function selectTimeRange(val: 'all' | '0' | '1' | '2') {
  if (timeRangeValue.value === val) return
  timeRangeValue.value = val
  reloadNotes()
}

function resetSortAndTime() {
  sortValue.value = 'all'
  timeRangeValue.value = 'all'
  reloadNotes()
}

function handleDocumentClick(event: MouseEvent) {
  if (!filterPanelOpen.value) return
  const target = event.target as Node | null
  if (filterPopoverRef.value && target && !filterPopoverRef.value.contains(target)) {
    filterPanelOpen.value = false
  }
}

function handleDocumentKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape' && filterPanelOpen.value) {
    filterPanelOpen.value = false
  }
}

onMounted(() => {
  document.addEventListener('click', handleDocumentClick)
  document.addEventListener('keydown', handleDocumentKeydown)
})

onBeforeUnmount(() => {
  document.removeEventListener('click', handleDocumentClick)
  document.removeEventListener('keydown', handleDocumentKeydown)
})

// 笔记列表分页状态
const notes = ref<NoteCardModel[]>([])
const notePageNo = ref(1)
const noteTotalPage = ref(1)
const noteTotalCount = ref(0)
const loadingNotes = ref(false)

// 用户搜索分页状态
const users = ref<SearchUserItem[]>([])
const userPageNo = ref(1)
const userTotalPage = ref(1)
const userTotalCount = ref(0)
const loadingUsers = ref(false)
const followedSet = reactive(new Set<string>())
const followingBusy = reactive(new Set<string>())

const keyword = computed(() => (typeof route.query.q === 'string' ? route.query.q.trim() : ''))
const hasMoreNotes = computed(() => notePageNo.value < noteTotalPage.value)
const hasMoreUsers = computed(() => userPageNo.value < userTotalPage.value)

function pillStyle(active: boolean) {
  return active
    ? { backgroundColor: 'var(--nf-surface-subtle)', color: 'var(--nf-ink)', fontWeight: '600' }
    : { backgroundColor: 'transparent', color: 'var(--nf-ink-secondary)' }
}

function parseSort(): NoteSortType {
  return sortValue.value === 'all' ? null : (Number(sortValue.value) as NoteSortType)
}

function parseTimeRange(): PublishTimeRange {
  return timeRangeValue.value === 'all' ? null : (Number(timeRangeValue.value) as PublishTimeRange)
}

async function fetchNotePage(page: number, append: boolean) {
  loadingNotes.value = true
  try {
    const res = await searchNotes({
      keyword: keyword.value,
      pageNo: page,
      type: noteType.value,
      sort: parseSort(),
      publishTimeRange: parseTimeRange(),
    })

    const mapped: NoteCardModel[] = (res.data || []).map((item) => ({
      noteId: item.noteId,
      title: item.title,
      highlightTitle: item.highlightTitle,
      cover: item.cover,
      avatar: item.avatar,
      nickname: item.nickname,
      likeTotal: item.likeTotal,
      commentTotal: item.commentTotal,
      collectTotal: item.collectTotal,
      updateTime: item.updateTime,
      type: noteType.value === 1 ? 1 : 0,
    }))

    notes.value = append ? [...notes.value, ...mapped] : mapped
    notePageNo.value = res.pageNo || page
    noteTotalPage.value = res.totalPage || 1
    noteTotalCount.value = res.totalCount || mapped.length
  } catch {
    if (!append) {
      notes.value = []
      noteTotalCount.value = 0
    }
  } finally {
    loadingNotes.value = false
  }
}

async function fetchUserPage(page: number, append: boolean) {
  if (!keyword.value) {
    users.value = []
    userTotalCount.value = 0
    return
  }
  loadingUsers.value = true
  try {
    const res = await searchUsers({
      keyword: keyword.value,
      pageNo: page,
    })
    const rows = res.data || []
    users.value = append ? [...users.value, ...rows] : rows
    userPageNo.value = res.pageNo || page
    userTotalPage.value = res.totalPage || 1
    userTotalCount.value = res.totalCount || rows.length
  } catch {
    if (!append) {
      users.value = []
      userTotalCount.value = 0
    }
  } finally {
    loadingUsers.value = false
  }
}

function reloadNotes() {
  void fetchNotePage(1, false)
}

function loadMoreNotes() {
  if (loadingNotes.value || !hasMoreNotes.value) return
  void fetchNotePage(notePageNo.value + 1, true)
}

function loadMoreUsers() {
  if (loadingUsers.value || !hasMoreUsers.value) return
  void fetchUserPage(userPageNo.value + 1, true)
}

function selectNoteType(type: NoteTypeFilter) {
  activeTab.value = 'note'
  noteType.value = type
  reloadNotes()
}

function switchToUserTab() {
  activeTab.value = 'user'
  filterPanelOpen.value = false
  if (keyword.value) {
    void fetchUserPage(1, false)
  }
}

function resetAllFilters() {
  noteType.value = null
  sortValue.value = 'all'
  timeRangeValue.value = 'all'
  filterPanelOpen.value = false
  activeTab.value = 'note'
  void router.push({ name: 'discover' })
}

function handleSelectNote(note: NoteCardModel) {
  noteModalStore.openNote(note.noteId, note)
}

function goUserProfile(userId: EntityId) {
  void router.push({ name: 'profile', params: { userId } })
}

async function toggleFollow(userId: EntityId) {
  if (followingBusy.has(userId)) return
  if (!authStore.requireLogin('登录后即可关注创作者', () => void toggleFollow(userId))) return

  const wasFollowed = followedSet.has(userId)
  followingBusy.add(userId)
  if (wasFollowed) {
    followedSet.delete(userId)
  } else {
    followedSet.add(userId)
  }

  try {
    if (wasFollowed) {
      await unfollowUser(userId)
      toastStore.show('已取消关注')
    } else {
      await followUser(userId)
      toastStore.show('关注成功', 'success')
    }
  } catch {
    if (wasFollowed) {
      followedSet.add(userId)
    } else {
      followedSet.delete(userId)
    }
  } finally {
    followingBusy.delete(userId)
  }
}

// 监听路由搜索词变化，自动刷新当前 Tab 数据
watch(
  keyword,
  () => {
    if (activeTab.value === 'note') {
      reloadNotes()
    } else {
      void fetchUserPage(1, false)
    }
  },
  { immediate: true },
)

// 响应详情弹窗内的点赞/删除操作，局部同步瀑布流状态
watch(
  () => noteModalStore.lastSyncEvent,
  (event) => {
    if (!event) return
    if (event.deleted) {
      notes.value = notes.value.filter((item) => item.noteId !== event.noteId)
      return
    }
    const target = notes.value.find((item) => item.noteId === event.noteId)
    if (target) {
      if (event.isLiked !== undefined) target.isLiked = event.isLiked
      if (event.likeDelta) target.likeTotal = adjustCountText(target.likeTotal, event.likeDelta)
    }
  },
)
</script>
