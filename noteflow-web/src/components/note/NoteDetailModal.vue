<template>
  <Teleport to="body">
    <Transition
      enter-active-class="transition duration-200 ease-out"
      enter-from-class="opacity-0"
      enter-to-class="opacity-100"
      leave-active-class="transition duration-150 ease-in"
      leave-from-class="opacity-100"
      leave-to-class="opacity-0"
    >
      <div
        v-if="noteModalStore.open"
        class="fixed inset-0 z-[90] flex items-center justify-center p-3 sm:p-6 bg-black/45 backdrop-blur-xs"
        @click.self="closeModal"
      >
        <!-- 关闭悬浮钮 -->
        <button
          type="button"
          class="fixed top-4 right-4 z-[95] w-10 h-10 rounded-full bg-black/40 hover:bg-black/60 text-white flex items-center justify-center backdrop-blur-sm cursor-pointer transition-colors"
          aria-label="关闭笔记详情"
          @click="closeModal"
        >
          <X class="w-5 h-5" />
        </button>

        <!-- 24px 有机大圆角双栏详情容器（窄屏 flex 纵向防底部裁切，宽屏 12 列双栏） -->
        <div
          class="w-full max-w-[1060px] h-[90vh] lg:h-auto lg:max-h-[90vh] rounded-[24px] overflow-hidden shadow-2xl flex flex-col lg:grid lg:grid-cols-12"
          style="background-color: var(--nf-surface);"
        >
          <!-- 左侧媒体画廊（图文轮播 / 视频播放器） -->
          <div
            class="lg:col-span-7 relative flex items-center justify-center overflow-hidden h-[40vh] min-h-[220px] lg:h-auto lg:min-h-[600px] lg:max-h-[90vh] shrink-0"
            style="background-color: var(--nf-surface-subtle);"
          >
            <div v-if="loadingDetail && !displayImages.length && !detail?.videoUri" class="text-xs" style="color: var(--nf-ink-muted);">
              正在加载笔记内容...
            </div>

            <!-- 视频笔记 -->
            <video
              v-else-if="detail?.type === 1 && detail.videoUri"
              :src="detail.videoUri"
              controls
              playsinline
              class="w-full h-full max-h-[90vh] bg-black object-contain"
            />

            <!-- 图文轮播 -->
            <template v-else-if="displayImages.length > 0">
              <img
                :src="displayImages[activeImageIndex]"
                :alt="detail?.title || '笔记图片'"
                class="w-full h-full max-h-[90vh] object-contain select-none"
              />

              <span
                v-if="displayImages.length > 1"
                class="absolute top-4 right-4 px-3 py-1 rounded-full text-xs font-medium bg-black/45 text-white backdrop-blur-sm tabular-nums"
              >
                {{ activeImageIndex + 1 }} / {{ displayImages.length }}
              </span>

              <button
                v-if="displayImages.length > 1"
                type="button"
                class="absolute left-3 top-1/2 -translate-y-1/2 w-9 h-9 rounded-full bg-black/35 hover:bg-black/55 text-white flex items-center justify-center backdrop-blur-xs cursor-pointer transition-colors"
                aria-label="上一张"
                @click="prevImage"
              >
                <ChevronLeft class="w-5 h-5" />
              </button>

              <button
                v-if="displayImages.length > 1"
                type="button"
                class="absolute right-3 top-1/2 -translate-y-1/2 w-9 h-9 rounded-full bg-black/35 hover:bg-black/55 text-white flex items-center justify-center backdrop-blur-xs cursor-pointer transition-colors"
                aria-label="下一张"
                @click="nextImage"
              >
                <ChevronRight class="w-5 h-5" />
              </button>

              <div
                v-if="displayImages.length > 1"
                class="absolute bottom-4 left-1/2 -translate-x-1/2 flex items-center gap-1.5 px-2.5 py-1.5 rounded-full bg-black/25 backdrop-blur-xs"
              >
                <button
                  v-for="(_, idx) in displayImages"
                  :key="idx"
                  type="button"
                  class="h-1.5 rounded-full transition-all cursor-pointer"
                  :class="idx === activeImageIndex ? 'w-4 bg-white' : 'w-1.5 bg-white/50'"
                  @click="activeImageIndex = idx"
                />
              </div>
            </template>

            <!-- 纯文字无图占位 -->
            <div v-else class="p-10 text-center space-y-2 max-w-sm">
              <p class="text-base font-semibold" style="color: var(--nf-ink);">
                {{ detail?.title || noteModalStore.previewCard?.title || 'NoteFlow 笔记' }}
              </p>
              <p class="text-xs" style="color: var(--nf-ink-muted);">此笔记未附带封面媒体</p>
            </div>
          </div>

          <!-- 右侧：作者栏 + 滚动正文与评论 + 互动输入底栏 -->
          <div
            class="lg:col-span-5 flex-1 min-h-0 flex flex-col border-t lg:border-t-0 lg:border-l lg:max-h-[90vh]"
            style="border-color: var(--nf-border);"
          >
            <!-- 作者头栏 -->
            <div
              class="px-5 py-4 border-b flex items-center justify-between gap-3 shrink-0"
              style="border-color: var(--nf-border);"
            >
              <button
                type="button"
                class="flex items-center gap-3 min-w-0 text-left cursor-pointer group"
                @click="goAuthorProfile"
              >
                <UserAvatar
                  :src="detail?.avatar || noteModalStore.previewCard?.avatar"
                  :name="detail?.creatorName || noteModalStore.previewCard?.nickname || '创作者'"
                  :size="38"
                />
                <div class="min-w-0">
                  <div
                    class="text-[15px] font-semibold truncate transition-opacity group-hover:opacity-75"
                    style="color: var(--nf-ink);"
                  >
                    {{ detail?.creatorName || noteModalStore.previewCard?.nickname || 'NoteFlow 创作者' }}
                  </div>
                  <div class="text-[12px]" style="color: var(--nf-ink-muted);">
                    {{ formatDisplayTime(detail?.updateTime || noteModalStore.previewCard?.updateTime) || '刚刚发布' }}
                  </div>
                </div>
              </button>

              <!-- 作者本人管理菜单 / 访客关注按钮 -->
              <div class="flex items-center gap-2 shrink-0 relative">
                <template v-if="isAuthor">
                  <button
                    type="button"
                    class="w-9 h-9 rounded-full flex items-center justify-center cursor-pointer nf-btn-subtle"
                    aria-label="管理笔记"
                    @click="manageMenuOpen = !manageMenuOpen"
                  >
                    <MoreHorizontal class="w-4 h-4" />
                  </button>

                  <div
                    v-if="manageMenuOpen"
                    class="absolute right-0 top-11 z-30 w-40 rounded-2xl p-1.5 shadow-xl border space-y-0.5"
                    style="background-color: var(--nf-surface); border-color: var(--nf-border);"
                  >
                    <button
                      type="button"
                      class="w-full px-3 py-2 rounded-xl text-xs text-left flex items-center gap-2 hover:bg-[var(--nf-surface-subtle)] cursor-pointer"
                      @click="handleEditNote"
                    >
                      <Pencil class="w-3.5 h-3.5" />
                      <span>编辑笔记</span>
                    </button>
                    <button
                      type="button"
                      class="w-full px-3 py-2 rounded-xl text-xs text-left flex items-center gap-2 hover:bg-[var(--nf-surface-subtle)] cursor-pointer"
                      @click="handleToggleTop(true)"
                    >
                      <Pin class="w-3.5 h-3.5" />
                      <span>置顶笔记</span>
                    </button>
                    <button
                      type="button"
                      class="w-full px-3 py-2 rounded-xl text-xs text-left flex items-center gap-2 hover:bg-[var(--nf-surface-subtle)] cursor-pointer"
                      @click="handleToggleTop(false)"
                    >
                      <PinOff class="w-3.5 h-3.5" />
                      <span>取消置顶</span>
                    </button>
                    <button
                      v-if="detail?.visible !== 1"
                      type="button"
                      class="w-full px-3 py-2 rounded-xl text-xs text-left flex items-center gap-2 hover:bg-[var(--nf-surface-subtle)] cursor-pointer"
                      @click="handleOnlyMe"
                    >
                      <Lock class="w-3.5 h-3.5" />
                      <span>设为仅自己可见</span>
                    </button>
                    <button
                      v-else
                      type="button"
                      class="w-full px-3 py-2 rounded-xl text-xs text-left flex items-center gap-2 hover:bg-[var(--nf-surface-subtle)] cursor-pointer"
                      @click="handleVisiblePublic"
                    >
                      <Globe class="w-3.5 h-3.5" />
                      <span>设为公开可见</span>
                    </button>
                    <button
                      type="button"
                      class="w-full px-3 py-2 rounded-xl text-xs text-left flex items-center gap-2 hover:bg-[var(--nf-danger-soft)] cursor-pointer"
                      style="color: var(--nf-danger);"
                      @click="handleDeleteNote"
                    >
                      <Trash2 class="w-3.5 h-3.5" />
                      <span>删除笔记</span>
                    </button>
                  </div>
                </template>

                <button
                  v-else-if="detail?.creatorId"
                  type="button"
                  :disabled="followBusy"
                  class="px-4 py-1.5 rounded-full text-xs font-semibold cursor-pointer transition-colors"
                  :class="followedAuthor ? 'nf-btn-subtle' : 'nf-btn-brand'"
                  @click="handleToggleFollow"
                >
                  {{ followedAuthor ? '已关注' : '关注' }}
                </button>
              </div>
            </div>

            <!-- 滚动正文与二级评论区 -->
            <div class="flex-1 overflow-y-auto px-5 py-4 space-y-5">
              <div class="space-y-3">
                <h2 class="text-[18px] font-semibold leading-snug" style="color: var(--nf-ink);">
                  {{ detail?.title || noteModalStore.previewCard?.title }}
                </h2>

                <p
                  v-if="detail?.content"
                  class="text-[15px] leading-[1.72] whitespace-pre-wrap break-words"
                  style="color: var(--nf-ink);"
                >
                  {{ detail.content }}
                </p>

                <div class="flex flex-wrap items-center gap-1.5 pt-1">
                  <span
                    v-if="detail?.topicName"
                    class="px-2.5 py-0.5 rounded-full text-xs font-medium"
                    style="background-color: var(--nf-brand-soft); color: var(--nf-brand-text);"
                  >
                    # {{ detail.topicName }}
                  </span>
                  <span
                    v-if="detail?.visible === 1"
                    class="px-2.5 py-0.5 rounded-full text-xs flex items-center gap-1"
                    style="background-color: var(--nf-surface-subtle); color: var(--nf-ink-secondary);"
                  >
                    <Lock class="w-3 h-3" />
                    仅自己可见
                  </span>
                </div>
              </div>

              <div class="border-t pt-4" style="border-color: var(--nf-border);">
                <CommentSection
                  ref="commentSectionRef"
                  :note-id="noteModalStore.activeNoteId"
                  :note-creator-id="detail?.creatorId"
                  @reply="handleStartReply"
                />
              </div>
            </div>

            <!-- 底部互动与评论发送栏 -->
            <div
              class="px-4 py-3 border-t shrink-0 space-y-2.5"
              style="border-color: var(--nf-border); background-color: var(--nf-surface);"
            >
              <!-- 正在回复提示条 -->
              <div
                v-if="replyTarget"
                class="flex items-center justify-between px-3 py-1.5 rounded-xl text-xs"
                style="background-color: var(--nf-surface-subtle); color: var(--nf-ink-secondary);"
              >
                <span>回复 @{{ replyTarget.nickname }}</span>
                <button type="button" class="nf-link-subtle cursor-pointer font-medium" @click="replyTarget = null">
                  取消
                </button>
              </div>

              <!-- 评论配图预览 -->
              <div
                v-if="commentImageUrl"
                class="flex items-center gap-2 px-3 py-1.5 rounded-xl text-xs"
                style="background-color: var(--nf-surface-subtle);"
              >
                <img :src="commentImageUrl" alt="待发评论配图" class="w-9 h-9 rounded-lg object-cover" />
                <span class="flex-1 truncate" style="color: var(--nf-ink-secondary);">已附加 1 张评论图片</span>
                <button
                  type="button"
                  class="nf-link-muted cursor-pointer"
                  @click="commentImageUrl = ''"
                >
                  移除
                </button>
              </div>

              <!-- 评论输入框 -->
              <form class="flex items-center gap-2" @submit.prevent="handlePublishComment">
                <label
                  class="w-9 h-9 rounded-full flex items-center justify-center shrink-0 cursor-pointer nf-btn-subtle"
                  :title="uploadingCommentImg ? '图片上传中...' : '附加图片'"
                >
                  <ImagePlus class="w-4 h-4" style="color: var(--nf-ink-secondary);" />
                  <input
                    type="file"
                    accept="image/*"
                    class="hidden"
                    :disabled="uploadingCommentImg"
                    @change="handleCommentImagePick"
                  />
                </label>

                <input
                  v-model="commentDraft"
                  type="text"
                  :placeholder="replyTarget ? `回复 @${replyTarget.nickname}...` : '说点什么...'"
                  class="flex-1 min-w-0 px-4 py-2 rounded-full text-xs outline-none border border-transparent focus:border-[var(--nf-brand)] transition-colors"
                  style="background-color: var(--nf-surface-subtle); color: var(--nf-ink);"
                />

                <button
                  type="submit"
                  :disabled="submittingComment || uploadingCommentImg"
                  class="px-4 py-2 rounded-full text-xs font-semibold nf-btn-brand cursor-pointer shrink-0"
                >
                  {{ submittingComment ? '发送中' : '发送' }}
                </button>
              </form>

              <!-- 陶土橘点赞 + 蜂蜜金收藏（乐观更新 + 防连点锁） -->
              <div class="flex items-center justify-between pt-0.5 px-1">
                <div class="flex items-center gap-3">
                  <button
                    type="button"
                    :disabled="likePending"
                    class="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full text-xs font-medium cursor-pointer transition-colors"
                    :style="
                      isLiked
                        ? { backgroundColor: 'var(--nf-like-soft)', color: 'var(--nf-like)' }
                        : { backgroundColor: 'var(--nf-surface-subtle)', color: 'var(--nf-ink-secondary)' }
                    "
                    @click="handleToggleLike"
                  >
                    <Heart class="w-4 h-4" :class="isLiked ? 'fill-current' : ''" />
                    <span class="tabular-nums">{{ likeCountText }}</span>
                  </button>

                  <button
                    type="button"
                    :disabled="collectPending"
                    class="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full text-xs font-medium cursor-pointer transition-colors"
                    :style="
                      isCollected
                        ? { backgroundColor: 'var(--nf-collect-soft)', color: 'var(--nf-collect)' }
                        : { backgroundColor: 'var(--nf-surface-subtle)', color: 'var(--nf-ink-secondary)' }
                    "
                    @click="handleToggleCollect"
                  >
                    <Bookmark class="w-4 h-4" :class="isCollected ? 'fill-current' : ''" />
                    <span class="tabular-nums">{{ collectCountText }}</span>
                  </button>
                </div>

                <span class="text-[11px]" style="color: var(--nf-ink-muted);">
                  ESC 关闭
                </span>
              </div>
            </div>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import {
  Bookmark,
  ChevronLeft,
  ChevronRight,
  Globe,
  Heart,
  ImagePlus,
  Lock,
  MoreHorizontal,
  Pencil,
  Pin,
  PinOff,
  Trash2,
  X,
} from 'lucide-vue-next'
import type { EntityId } from '@/types/common'
import type { NoteDetail } from '@/types/note'
import {
  collectNote,
  deleteNote,
  getNoteDetail,
  getNoteLikeAndCollectStatus,
  likeNote,
  setNoteTop,
  setNoteVisibleOnlyMe,
  setNoteVisiblePublic,
  uncollectNote,
  unlikeNote,
} from '@/api/note'
import { publishComment } from '@/api/comment'
import { followUser, unfollowUser } from '@/api/relation'
import { uploadFile } from '@/api/oss'
import { useAuthStore } from '@/stores/auth'
import { useNoteModalStore } from '@/stores/noteModal'
import { useToastStore } from '@/stores/toast'
import { ApiError } from '@/utils/request'
import { adjustCountText, formatDisplayTime } from '@/utils/format'
import UserAvatar from '@/components/common/UserAvatar.vue'
import CommentSection from './CommentSection.vue'

const router = useRouter()
const authStore = useAuthStore()
const noteModalStore = useNoteModalStore()
const toastStore = useToastStore()

const detail = ref<NoteDetail | null>(null)
const loadingDetail = ref(false)
const activeImageIndex = ref(0)
const manageMenuOpen = ref(false)

// 互动状态（点赞/收藏乐观更新 + 防连点锁）
const isLiked = ref(false)
const isCollected = ref(false)
const likeCountText = ref('0')
const collectCountText = ref('0')
const likePending = ref(false)
const collectPending = ref(false)

// 作者关注状态
const followedAuthor = ref(false)
const followBusy = ref(false)

// 评论输入与回复目标
const commentSectionRef = ref<InstanceType<typeof CommentSection> | null>(null)
const commentDraft = ref('')
const commentImageUrl = ref('')
const uploadingCommentImg = ref(false)
const submittingComment = ref(false)
const replyTarget = ref<{ commentId: EntityId; nickname: string } | null>(null)

const displayImages = computed(() => {
  if (detail.value?.imgUris && detail.value.imgUris.length > 0) {
    return detail.value.imgUris
  }
  if (noteModalStore.previewCard?.cover) {
    return [noteModalStore.previewCard.cover]
  }
  return []
})

const isAuthor = computed(() =>
  Boolean(authStore.currentUserId && detail.value?.creatorId === authStore.currentUserId),
)

function closeModal() {
  manageMenuOpen.value = false
  noteModalStore.closeNote()
}

function prevImage() {
  if (displayImages.value.length <= 1) return
  activeImageIndex.value =
    (activeImageIndex.value - 1 + displayImages.value.length) % displayImages.value.length
}

function nextImage() {
  if (displayImages.value.length <= 1) return
  activeImageIndex.value = (activeImageIndex.value + 1) % displayImages.value.length
}

function onKeydown(e: KeyboardEvent) {
  if (!noteModalStore.open) return
  if (e.key === 'Escape') closeModal()
  if (e.key === 'ArrowLeft') prevImage()
  if (e.key === 'ArrowRight') nextImage()
}

onMounted(() => window.addEventListener('keydown', onKeydown))
onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown))

async function loadNoteDetail(noteId: EntityId) {
  loadingDetail.value = true
  activeImageIndex.value = 0
  manageMenuOpen.value = false
  replyTarget.value = null
  followedAuthor.value = false

  // 先用列表预览卡填充计数和初始状态，避免闪烁
  isLiked.value = Boolean(noteModalStore.previewCard?.isLiked)
  isCollected.value = false
  likeCountText.value = noteModalStore.previewCard?.likeTotal ?? '0'
  collectCountText.value = noteModalStore.previewCard?.collectTotal ?? '0'

  try {
    const data = await getNoteDetail(noteId)
    detail.value = data

    // 登录用户并行查询点赞与收藏真实状态
    if (authStore.isLoggedIn) {
      try {
        const status = await getNoteLikeAndCollectStatus(noteId)
        isLiked.value = status.isLiked
        isCollected.value = status.isCollected
      } catch {
        // 状态查询失败不影响详情阅读
      }
    }
  } catch {
    detail.value = null
  } finally {
    loadingDetail.value = false
  }
}

watch(
  () => [noteModalStore.open, noteModalStore.activeNoteId] as const,
  ([isOpen, noteId]) => {
    if (isOpen && noteId) {
      void loadNoteDetail(noteId)
    } else if (!isOpen) {
      detail.value = null
      commentDraft.value = ''
      commentImageUrl.value = ''
      replyTarget.value = null
    }
  },
)

function goAuthorProfile() {
  const uid = detail.value?.creatorId || noteModalStore.previewCard?.creatorId
  if (!uid) return
  closeModal()
  void router.push({ name: 'profile', params: { userId: uid } })
}

/**
 * 点赞笔记：乐观更新（失败自动回滚）+ 请求中防连点锁
 */
async function handleToggleLike() {
  const noteId = noteModalStore.activeNoteId
  if (!noteId || likePending.value) return
  if (!authStore.requireLogin('登录后即可点赞喜欢的笔记', () => void handleToggleLike())) return

  const prevLiked = isLiked.value
  const prevCount = likeCountText.value
  const nextLiked = !prevLiked
  const delta = nextLiked ? 1 : -1

  likePending.value = true
  isLiked.value = nextLiked
  likeCountText.value = adjustCountText(prevCount, delta)

  try {
    if (nextLiked) {
      await likeNote(noteId)
    } else {
      await unlikeNote(noteId)
    }
    noteModalStore.emitSync({ noteId, isLiked: nextLiked, likeDelta: delta })
  } catch {
    isLiked.value = prevLiked
    likeCountText.value = prevCount
  } finally {
    likePending.value = false
  }
}

/**
 * 收藏笔记：乐观更新（失败自动回滚）+ 请求中防连点锁
 */
async function handleToggleCollect() {
  const noteId = noteModalStore.activeNoteId
  if (!noteId || collectPending.value) return
  if (!authStore.requireLogin('登录后即可收藏笔记到灵感库', () => void handleToggleCollect())) return

  const prevCollected = isCollected.value
  const prevCount = collectCountText.value
  const nextCollected = !prevCollected

  collectPending.value = true
  isCollected.value = nextCollected
  collectCountText.value = adjustCountText(prevCount, nextCollected ? 1 : -1)

  try {
    if (nextCollected) {
      await collectNote(noteId)
      toastStore.show('已收藏该笔记', 'success')
    } else {
      await uncollectNote(noteId)
      toastStore.show('已取消收藏')
    }
    noteModalStore.emitSync({ noteId, isCollected: nextCollected })
  } catch {
    isCollected.value = prevCollected
    collectCountText.value = prevCount
  } finally {
    collectPending.value = false
  }
}

async function handleToggleFollow() {
  const targetId = detail.value?.creatorId
  if (!targetId || followBusy.value) return
  if (!authStore.requireLogin('登录后即可关注感兴趣的创作者', () => void handleToggleFollow())) return

  const prev = followedAuthor.value
  followBusy.value = true
  followedAuthor.value = !prev

  try {
    if (!prev) {
      await followUser(targetId)
      toastStore.show('关注成功', 'success')
    } else {
      await unfollowUser(targetId)
      toastStore.show('已取消关注')
    }
  } catch (err) {
    // 后端返回 RELATION-20004（已关注该用户）时直接同步为已关注态，便于后续直接取关
    if (!prev && err instanceof ApiError && err.errorCode === 'RELATION-20004') {
      followedAuthor.value = true
    } else {
      followedAuthor.value = prev
    }
  } finally {
    followBusy.value = false
  }
}

function handleStartReply(target: { commentId: EntityId; nickname: string }) {
  replyTarget.value = target
}

async function handleCommentImagePick(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return

  if (!authStore.requireLogin('登录后即可上传评论图片')) return
  uploadingCommentImg.value = true
  try {
    const url = await uploadFile(file)
    commentImageUrl.value = url
    toastStore.show('图片已就绪', 'success')
  } finally {
    uploadingCommentImg.value = false
  }
}

async function handlePublishComment() {
  const noteId = noteModalStore.activeNoteId
  if (!noteId) return
  if (!authStore.requireLogin('登录后即可发表评论', () => void handlePublishComment())) return

  const content = commentDraft.value.trim()
  if (!content && !commentImageUrl.value) {
    toastStore.show('请输入评论内容或上传图片', 'warning')
    return
  }

  submittingComment.value = true
  try {
    await publishComment({
      noteId,
      content: content || undefined,
      imageUrl: commentImageUrl.value || undefined,
      replyCommentId: replyTarget.value?.commentId,
    })
    commentDraft.value = ''
    commentImageUrl.value = ''
    replyTarget.value = null
    toastStore.show('评论已提交，异步入库后将自动展示', 'success')
    // 评论走 MQ 异步落库，稍作延迟刷新一级评论列表
    window.setTimeout(() => {
      void commentSectionRef.value?.refreshComments()
    }, 600)
  } catch {
    // 业务错误已由 Axios 拦截器统一提示
  } finally {
    submittingComment.value = false
  }
}

function handleEditNote() {
  if (!detail.value?.id) return
  const noteId = detail.value.id
  closeModal()
  void router.push({ name: 'publish', query: { edit: noteId } })
}

async function handleToggleTop(isTop: boolean) {
  if (!detail.value?.id) return
  manageMenuOpen.value = false
  try {
    await setNoteTop({ id: detail.value.id, isTop })
    toastStore.show(isTop ? '已置顶该笔记' : '已取消置顶', 'success')
  } catch {
    // 已由全局拦截器提示
  }
}

async function handleOnlyMe() {
  if (!detail.value?.id) return
  manageMenuOpen.value = false
  try {
    await setNoteVisibleOnlyMe(detail.value.id)
    if (detail.value) {
      detail.value = { ...detail.value, visible: 1 }
      noteModalStore.emitSync({ noteId: detail.value.id, visible: 1 })
    }
    toastStore.show('已设为仅自己可见', 'success')
  } catch {
    // 已由全局拦截器提示
  }
}

async function handleVisiblePublic() {
  if (!detail.value?.id) return
  manageMenuOpen.value = false
  try {
    await setNoteVisiblePublic(detail.value.id)
    if (detail.value) {
      detail.value = { ...detail.value, visible: 0 }
      noteModalStore.emitSync({ noteId: detail.value.id, visible: 0 })
    }
    toastStore.show('已取消仅自己可见，恢复为公开可见', 'success')
  } catch {
    // 已由全局拦截器提示
  }
}

async function handleDeleteNote() {
  if (!detail.value?.id) return
  if (!window.confirm('确认删除这条笔记吗？删除后将无法恢复。')) return
  manageMenuOpen.value = false
  const noteId = detail.value.id
  try {
    await deleteNote(noteId)
    toastStore.show('笔记已删除', 'success')
    noteModalStore.emitSync({ noteId, deleted: true })
    closeModal()
  } catch {
    // 已由全局拦截器提示
  }
}
</script>
