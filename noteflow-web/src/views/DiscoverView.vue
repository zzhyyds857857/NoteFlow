<template>
  <section class="space-y-5">
    <!-- 顶部筛选胶囊工具条（完全对接 POST /search/search/note 与 /search/search/user） -->
    <div class="flex flex-wrap items-center justify-between gap-3">
      <!-- 左侧：发现流 / 笔记类型 / 找用户切换 -->
      <div class="flex items-center gap-1.5 overflow-x-auto no-scrollbar py-0.5">
        <button
          type="button"
          class="px-4 py-1.5 rounded-full text-xs cursor-pointer transition-colors whitespace-nowrap"
          :style="pillStyle(activeTab === 'note' && noteType === null)"
          @click="selectNoteType(null)"
        >
          全部笔记
        </button>
        <button
          type="button"
          class="px-4 py-1.5 rounded-full text-xs cursor-pointer transition-colors whitespace-nowrap"
          :style="pillStyle(activeTab === 'note' && noteType === 0)"
          @click="selectNoteType(0)"
        >
          图文
        </button>
        <button
          type="button"
          class="px-4 py-1.5 rounded-full text-xs cursor-pointer transition-colors whitespace-nowrap"
          :style="pillStyle(activeTab === 'note' && noteType === 1)"
          @click="selectNoteType(1)"
        >
          视频
        </button>
        <span class="w-px h-3.5 mx-1 shrink-0" style="background-color: var(--nf-border);" />
        <button
          type="button"
          class="px-4 py-1.5 rounded-full text-xs cursor-pointer transition-colors whitespace-nowrap"
          :style="pillStyle(activeTab === 'user')"
          @click="switchToUserTab"
        >
          创作者
        </button>
      </div>

      <!-- 右侧：笔记排序与时间范围 -->
      <div v-if="activeTab === 'note'" class="flex items-center gap-2 text-xs overflow-x-auto no-scrollbar">
        <select
          v-model="sortValue"
          class="px-3.5 py-1.5 rounded-full text-xs outline-none cursor-pointer"
          style="background-color: var(--nf-surface-subtle); color: var(--nf-ink-secondary);"
          @change="reloadNotes"
        >
          <option value="all">综合推荐</option>
          <option value="0">最新发布</option>
          <option value="1">最多点赞</option>
          <option value="2">最多评论</option>
          <option value="3">最多收藏</option>
        </select>

        <select
          v-model="timeRangeValue"
          class="px-3.5 py-1.5 rounded-full text-xs outline-none cursor-pointer"
          style="background-color: var(--nf-surface-subtle); color: var(--nf-ink-secondary);"
          @change="reloadNotes"
        >
          <option value="all">时间：不限</option>
          <option value="0">一天内</option>
          <option value="1">一周内</option>
          <option value="2">半年内</option>
        </select>
      </div>
    </div>

    <!-- 搜索词提示条 -->
    <div
      v-if="keyword"
      class="flex items-center justify-between gap-2 px-4 py-2.5 rounded-2xl text-xs"
      style="background-color: var(--nf-surface-subtle); color: var(--nf-ink-secondary);"
    >
      <span>
        当前搜索：<strong style="color: var(--nf-ink);">“{{ keyword }}”</strong>
        <template v-if="activeTab === 'note' && !loadingNotes"> · 共 {{ noteTotalCount }} 条笔记</template>
        <template v-else-if="activeTab === 'user' && !loadingUsers"> · 共 {{ userTotalCount }} 位创作者</template>
      </span>
      <button type="button" class="hover:underline cursor-pointer" @click="resetAllFilters">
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
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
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
    ? { backgroundColor: 'var(--nf-ink)', color: '#ffffff', fontWeight: '600' }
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
  if (keyword.value) {
    void fetchUserPage(1, false)
  }
}

function resetAllFilters() {
  noteType.value = null
  sortValue.value = 'all'
  timeRangeValue.value = 'all'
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
