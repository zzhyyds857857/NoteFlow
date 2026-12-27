<template>
  <section class="space-y-8">
    <!-- 顶部柔和燕麦米资料头卡（仿小红书个人主页排布与字号层级） -->
    <div
      class="rounded-[24px] p-6 sm:p-8 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-6"
      style="background-color: var(--nf-surface-subtle);"
    >
      <div class="flex items-start gap-5 sm:gap-6 min-w-0">
        <UserAvatar
          :src="profile?.avatar"
          :name="profile?.nickname || 'NoteFlow 用户'"
          :size="96"
        />

        <div class="space-y-2 min-w-0">
          <div>
            <h1 class="text-[22px] font-bold tracking-tight leading-snug truncate" style="color: var(--nf-ink);">
              {{ profile?.nickname || (loadingProfile ? '加载中...' : '未命名用户') }}
            </h1>
            <div
              v-if="profile?.noteflowId"
              class="text-[12px] mt-1 tabular-nums"
              style="color: var(--nf-ink-muted);"
            >
              NoteFlow 号：{{ profile.noteflowId }}
            </div>
          </div>

          <p class="text-[14px] max-w-xl leading-relaxed pt-0.5" style="color: var(--nf-ink-secondary);">
            {{ profile?.introduction || '这个人很安静，还没有留下个人简介。' }}
          </p>

          <!-- 性别与年龄轻标签 -->
          <div class="flex flex-wrap items-center gap-2 text-[12px] pt-0.5">
            <span
              v-if="profile?.sex === 0 || profile?.sex === 1"
              class="px-2.5 py-0.5 rounded-full"
              style="background-color: var(--nf-surface); color: var(--nf-ink-secondary);"
            >
              {{ profile.sex === 1 ? '男' : '女' }}
              <template v-if="profile.age && profile.age > 0"> · {{ profile.age }} 岁</template>
            </span>
          </div>

          <!-- 关注 / 粉丝 / 获赞与收藏统计（小红书无下划线轻反馈） -->
          <div class="flex flex-wrap items-center gap-5 pt-1.5">
            <button
              type="button"
              class="group inline-flex items-baseline gap-1 px-2 py-1 -mx-2 rounded-lg cursor-pointer transition-colors hover:bg-[var(--nf-surface)]"
              @click="goRelations('following')"
            >
              <strong class="text-[15px] font-semibold tabular-nums" style="color: var(--nf-ink);">
                {{ profile?.followingTotal ?? '0' }}
              </strong>
              <span
                class="text-[13px] transition-colors group-hover:text-[var(--nf-ink)]"
                style="color: var(--nf-ink-secondary);"
              >
                关注
              </span>
            </button>
            <button
              type="button"
              class="group inline-flex items-baseline gap-1 px-2 py-1 -mx-2 rounded-lg cursor-pointer transition-colors hover:bg-[var(--nf-surface)]"
              @click="goRelations('fans')"
            >
              <strong class="text-[15px] font-semibold tabular-nums" style="color: var(--nf-ink);">
                {{ profile?.fansTotal ?? '0' }}
              </strong>
              <span
                class="text-[13px] transition-colors group-hover:text-[var(--nf-ink)]"
                style="color: var(--nf-ink-secondary);"
              >
                粉丝
              </span>
            </button>
            <div class="inline-flex items-baseline gap-1 py-1">
              <strong class="text-[15px] font-semibold tabular-nums" style="color: var(--nf-ink);">
                {{ profile?.likeAndCollectTotal ?? '0' }}
              </strong>
              <span class="text-[13px]" style="color: var(--nf-ink-secondary);">获赞与收藏</span>
            </div>
          </div>
        </div>
      </div>

      <!-- 右侧操作按钮 -->
      <div class="flex items-center gap-2.5 shrink-0">
        <template v-if="isOwnProfile">
          <button
            type="button"
            class="px-4 py-2 rounded-full text-xs font-medium cursor-pointer transition-colors hover:opacity-85"
            style="background-color: var(--nf-surface); color: var(--nf-ink);"
            @click="editModalOpen = true"
          >
            编辑资料
          </button>
          <RouterLink
            to="/publish"
            class="px-4 py-2 rounded-full text-xs font-semibold nf-btn-brand"
          >
            发布笔记
          </RouterLink>
        </template>

        <button
          v-else-if="resolvedUserId"
          type="button"
          :disabled="followBusy"
          class="px-5 py-2 rounded-full text-xs font-semibold cursor-pointer transition-colors"
          :class="isFollowing ? 'nf-btn-subtle' : 'nf-btn-brand'"
          @click="handleToggleFollow"
        >
          {{ isFollowing ? '已关注' : '关注' }}
        </button>
      </div>
    </div>

    <!-- 已发布笔记游标分页列表（严格对齐后端已提供接口） -->
    <div class="space-y-5">
      <div
        class="flex items-center justify-between pb-3 border-b"
        style="border-color: var(--nf-border);"
      >
        <div class="flex items-center gap-2">
          <span class="text-[15px] font-semibold" style="color: var(--nf-ink);">笔记</span>
          <span
            class="px-2.5 py-0.5 rounded-full text-[12px] tabular-nums"
            style="background-color: var(--nf-surface-subtle); color: var(--nf-ink-secondary);"
          >
            {{ profile?.noteTotal ?? notes.length }}
          </span>
        </div>
        <span class="text-xs" style="color: var(--nf-ink-muted);">游标分页加载</span>
      </div>

      <div v-if="missingUserIdHint" class="py-10 text-center text-xs" style="color: var(--nf-ink-muted);">
        暂未解析到当前账号的数字用户 ID，无法查询已发布笔记列表（待搜索索引同步或由个人页 URL 带入 userId 后即可展示）。
      </div>

      <div v-else-if="loadingNotes && notes.length === 0" class="nf-masonry">
        <div v-for="n in 4" :key="n" class="nf-note-card space-y-2.5 animate-pulse">
          <div class="aspect-[4/5] rounded-2xl" style="background-color: var(--nf-surface-subtle);" />
          <div class="h-3.5 w-3/4 rounded-full" style="background-color: var(--nf-surface-subtle);" />
        </div>
      </div>

      <div v-else-if="notes.length > 0" class="space-y-6">
        <div class="nf-masonry">
          <NoteCard
            v-for="item in notes"
            :key="item.noteId"
            :note="item"
            @select="handleSelectNote"
          />
        </div>

        <div class="text-center">
          <button
            v-if="nextCursor"
            type="button"
            :disabled="loadingNotes"
            class="px-6 py-2.5 rounded-full text-xs font-medium nf-btn-subtle cursor-pointer"
            @click="loadMorePublished"
          >
            {{ loadingNotes ? '加载中...' : '加载更多笔记' }}
          </button>
          <p v-else class="text-xs" style="color: var(--nf-ink-muted);">— 已展示全部已发布笔记 —</p>
        </div>
      </div>

      <EmptyState
        v-else
        title="暂未发布任何笔记"
        :description="isOwnProfile ? '去记录你的第一篇图文或视频灵感吧。' : '这位创作者还没有公开内容。'"
      >
        <template v-if="isOwnProfile" #action>
          <RouterLink
            to="/publish"
            class="inline-block px-5 py-2 rounded-full text-xs font-semibold nf-btn-brand"
          >
            立即创作
          </RouterLink>
        </template>
      </EmptyState>
    </div>

    <!-- 个人资料编辑 & 修改密码弹窗 -->
    <EditProfileModal
      :visible="editModalOpen"
      :user-id="resolvedUserId"
      :profile="profile"
      @close="editModalOpen = false"
      @saved="handleProfileSaved"
    />
  </section>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import type { EntityId } from '@/types/common'
import type { NoteCardModel } from '@/types/note'
import type { UserProfile } from '@/types/user'
import { getUserProfile } from '@/api/user'
import { getPublishedNoteList } from '@/api/note'
import { followUser, unfollowUser } from '@/api/relation'
import { useAuthStore } from '@/stores/auth'
import { useNoteModalStore } from '@/stores/noteModal'
import { useToastStore } from '@/stores/toast'
import { ApiError } from '@/utils/request'
import { adjustCountText } from '@/utils/format'
import UserAvatar from '@/components/common/UserAvatar.vue'
import NoteCard from '@/components/note/NoteCard.vue'
import EmptyState from '@/components/common/EmptyState.vue'
import EditProfileModal from '@/components/profile/EditProfileModal.vue'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const noteModalStore = useNoteModalStore()
const toastStore = useToastStore()

const profile = ref<UserProfile | null>(null)
const loadingProfile = ref(false)
const notes = ref<NoteCardModel[]>([])
const nextCursor = ref<EntityId | null>(null)
const loadingNotes = ref(false)

const editModalOpen = ref(false)
const isFollowing = ref(false)
const followBusy = ref(false)

const routeUserId = computed<EntityId>(() =>
  typeof route.params.userId === 'string' ? route.params.userId : '',
)

const isOwnProfile = computed(() => {
  if (!authStore.isLoggedIn) return false
  if (!routeUserId.value) return true
  if (authStore.currentUserId && routeUserId.value === authStore.currentUserId) return true
  if (
    authStore.profile?.noteflowId &&
    profile.value?.noteflowId &&
    authStore.profile.noteflowId === profile.value.noteflowId
  ) {
    return true
  }
  return false
})

const resolvedUserId = computed<EntityId>(
  () => routeUserId.value || profile.value?.userId || authStore.currentUserId || '',
)

const missingUserIdHint = computed(() => !loadingProfile.value && !resolvedUserId.value)

async function loadProfileAndNotes() {
  if (!routeUserId.value && !authStore.isLoggedIn) {
    authStore.openAuthModal('登录后即可查看个人主页')
    return
  }

  loadingProfile.value = true
  isFollowing.value = false
  try {
    if (!routeUserId.value) {
      profile.value = await authStore.fetchCurrentProfile(false)
    } else {
      profile.value = await getUserProfile(routeUserId.value)
    }
  } catch {
    profile.value = null
  } finally {
    loadingProfile.value = false
  }

  if (resolvedUserId.value) {
    await fetchPublished(null, false)
  } else {
    notes.value = []
    nextCursor.value = null
  }
}

async function fetchPublished(cursor: EntityId | null, append: boolean) {
  if (!resolvedUserId.value) return
  loadingNotes.value = true
  try {
    const res = await getPublishedNoteList(resolvedUserId.value, cursor)
    const mapped: NoteCardModel[] = res.notes.map((item) => ({
      noteId: item.noteId,
      type: item.type,
      cover: item.cover,
      videoUri: item.videoUri,
      title: item.title,
      creatorId: item.creatorId,
      nickname: item.nickname || profile.value?.nickname,
      avatar: item.avatar || profile.value?.avatar,
      likeTotal: item.likeTotal,
      isLiked: item.isLiked,
      visible: item.visible,
    }))
    notes.value = append ? [...notes.value, ...mapped] : mapped
    nextCursor.value = res.nextCursor
  } catch {
    if (!append) {
      notes.value = []
      nextCursor.value = null
    }
  } finally {
    loadingNotes.value = false
  }
}

function loadMorePublished() {
  if (loadingNotes.value || !nextCursor.value) return
  void fetchPublished(nextCursor.value, true)
}

function handleSelectNote(note: NoteCardModel) {
  noteModalStore.openNote(note.noteId, note)
}

function goRelations(tab: 'following' | 'fans') {
  if (!resolvedUserId.value) {
    toastStore.show('未获取到用户 ID，暂无法打开关系列表', 'warning')
    return
  }
  void router.push({
    name: 'relations',
    params: { userId: resolvedUserId.value },
    query: { tab },
  })
}

async function handleToggleFollow() {
  if (!resolvedUserId.value || followBusy.value) return
  if (!authStore.requireLogin('登录后即可关注该创作者', () => void handleToggleFollow())) return

  const prev = isFollowing.value
  followBusy.value = true
  isFollowing.value = !prev

  try {
    if (!prev) {
      await followUser(resolvedUserId.value)
      toastStore.show('关注成功', 'success')
    } else {
      await unfollowUser(resolvedUserId.value)
      toastStore.show('已取消关注')
    }
  } catch (err) {
    if (!prev && err instanceof ApiError && err.errorCode === 'RELATION-20004') {
      isFollowing.value = true
    } else {
      isFollowing.value = prev
    }
  } finally {
    followBusy.value = false
  }
}

async function handleProfileSaved() {
  await authStore.fetchCurrentProfile(true)
  await loadProfileAndNotes()
}

watch(
  () => [routeUserId.value, authStore.isLoggedIn] as const,
  () => {
    void loadProfileAndNotes()
  },
  { immediate: true },
)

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
      if (event.visible !== undefined) target.visible = event.visible
    }
  },
)
</script>
