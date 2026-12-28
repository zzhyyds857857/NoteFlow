<template>
  <div class="flex items-start gap-3">
    <button
      type="button"
      class="shrink-0 mt-0.5 cursor-pointer"
      @click="goUserProfile(comment.userId)"
    >
      <UserAvatar :src="comment.avatar" :name="comment.nickname || '用户'" :size="36" />
    </button>

    <div class="flex-1 min-w-0 space-y-2">
      <!-- 一级评论主体（仿小红书：柔和常规昵称 + 深墨 14px 正文） -->
      <div>
        <div class="flex items-center justify-between gap-2">
          <div class="flex items-center gap-1.5 min-w-0">
            <button
              type="button"
              class="nf-link-subtle text-[13px] font-normal truncate cursor-pointer"
              @click="goUserProfile(comment.userId)"
            >
              {{ comment.nickname || '匿名用户' }}
            </button>
            <span
              v-if="noteCreatorId && comment.userId === noteCreatorId"
              class="px-1.5 py-0.5 rounded-full text-[10px] font-medium shrink-0"
              style="background-color: var(--nf-brand-soft); color: var(--nf-brand-text);"
            >
              作者
            </span>
          </div>

          <!-- 评论点赞（乐观更新 + 防连点锁） -->
          <button
            type="button"
            class="inline-flex items-center gap-1 text-[12px] cursor-pointer transition-colors shrink-0"
            :style="{ color: likedMap[comment.commentId] ? 'var(--nf-like)' : 'var(--nf-ink-muted)' }"
            :disabled="likingIds.has(comment.commentId)"
            @click="toggleCommentLike(comment.commentId)"
          >
            <Heart class="w-3.5 h-3.5" :class="likedMap[comment.commentId] ? 'fill-current' : ''" />
            <span class="tabular-nums">{{ likeCountMap[comment.commentId] ?? comment.likeTotal }}</span>
          </button>
        </div>

        <p
          v-if="comment.content"
          class="text-[14px] leading-[1.6] mt-1 whitespace-pre-wrap break-words"
          style="color: var(--nf-ink);"
        >
          {{ comment.content }}
        </p>

        <a
          v-if="comment.imageUrl"
          :href="comment.imageUrl"
          target="_blank"
          rel="noopener noreferrer"
          class="inline-block mt-2 rounded-xl overflow-hidden max-w-[160px]"
        >
          <img :src="comment.imageUrl" alt="评论配图" class="max-h-36 object-cover rounded-xl" />
        </a>

        <div class="flex items-center gap-3.5 mt-1.5 text-[12px]" style="color: var(--nf-ink-muted);">
          <span>{{ formatDisplayTime(comment.createTime) }}</span>
          <button
            type="button"
            class="nf-link-muted cursor-pointer"
            @click="emit('reply', { commentId: comment.commentId, nickname: comment.nickname || '用户' })"
          >
            回复
          </button>
          <button
            v-if="canDelete(comment.userId)"
            type="button"
            class="cursor-pointer transition-opacity hover:opacity-75"
            style="color: var(--nf-danger);"
            @click="handleDelete(comment.commentId, false)"
          >
            删除
          </button>
        </div>
      </div>

      <!-- 二级子评论区 -->
      <div
        v-if="hasChildSection"
        class="space-y-3 pt-1"
      >
        <!-- 未展开全量时展示后端预带的首条回复 -->
        <div
          v-if="!expanded && comment.firstReplyComment"
          class="flex gap-2.5"
        >
          <UserAvatar
            :src="comment.firstReplyComment.avatar"
            :name="comment.firstReplyComment.nickname || '用户'"
            :size="24"
          />
          <div class="flex-1 min-w-0">
            <div class="text-[13px] flex items-center gap-1.5">
              <span class="font-normal" style="color: var(--nf-ink-secondary);">
                {{ comment.firstReplyComment.nickname || '用户' }}
              </span>
              <span
                v-if="noteCreatorId && comment.firstReplyComment.userId === noteCreatorId"
                class="px-1.5 py-0.2 rounded-full text-[10px]"
                style="background-color: var(--nf-brand-soft); color: var(--nf-brand-text);"
              >
                作者
              </span>
            </div>
            <p class="text-[14px] leading-[1.6] mt-0.5 break-words" style="color: var(--nf-ink);">
              {{ comment.firstReplyComment.content }}
            </p>
            <div class="flex items-center gap-3 mt-1 text-[12px]" style="color: var(--nf-ink-muted);">
              <span>{{ formatDisplayTime(comment.firstReplyComment.createTime) }}</span>
              <button
                type="button"
                class="nf-link-muted cursor-pointer"
                @click="
                  emit('reply', {
                    commentId: comment.firstReplyComment.commentId,
                    nickname: comment.firstReplyComment.nickname || '用户',
                  })
                "
              >
                回复
              </button>
            </div>
          </div>
        </div>

        <!-- 展开后的二级分页列表 -->
        <template v-if="expanded">
          <div
            v-for="child in childComments"
            :key="child.commentId"
            class="flex gap-2.5"
          >
            <button type="button" class="shrink-0 mt-0.5 cursor-pointer" @click="goUserProfile(child.userId)">
              <UserAvatar :src="child.avatar" :name="child.nickname || '用户'" :size="24" />
            </button>
            <div class="flex-1 min-w-0">
              <div class="flex items-center justify-between gap-2">
                <div class="text-[13px] flex flex-wrap items-center gap-1">
                  <button
                    type="button"
                    class="nf-link-subtle font-normal cursor-pointer"
                    @click="goUserProfile(child.userId)"
                  >
                    {{ child.nickname || '用户' }}
                  </button>
                  <span
                    v-if="noteCreatorId && child.userId === noteCreatorId"
                    class="px-1.5 py-0.2 rounded-full text-[10px]"
                    style="background-color: var(--nf-brand-soft); color: var(--nf-brand-text);"
                  >
                    作者
                  </span>
                  <template v-if="child.replyUserName">
                    <span style="color: var(--nf-ink-muted);">回复</span>
                    <span class="font-normal" style="color: var(--nf-ink-secondary);">
                      {{ child.replyUserName }}
                    </span>
                  </template>
                </div>

                <button
                  type="button"
                  class="inline-flex items-center gap-1 text-[12px] cursor-pointer shrink-0"
                  :style="{ color: likedMap[child.commentId] ? 'var(--nf-like)' : 'var(--nf-ink-muted)' }"
                  :disabled="likingIds.has(child.commentId)"
                  @click="toggleCommentLike(child.commentId, child.likeTotal)"
                >
                  <Heart class="w-3.5 h-3.5" :class="likedMap[child.commentId] ? 'fill-current' : ''" />
                  <span class="tabular-nums">{{ likeCountMap[child.commentId] ?? child.likeTotal }}</span>
                </button>
              </div>

              <p
                v-if="child.content"
                class="text-[14px] leading-[1.6] mt-0.5 whitespace-pre-wrap break-words"
                style="color: var(--nf-ink);"
              >
                {{ child.content }}
              </p>

              <a
                v-if="child.imageUrl"
                :href="child.imageUrl"
                target="_blank"
                rel="noopener noreferrer"
                class="inline-block mt-1.5 rounded-xl overflow-hidden max-w-[140px]"
              >
                <img :src="child.imageUrl" alt="回复配图" class="max-h-28 object-cover rounded-xl" />
              </a>

              <div class="flex items-center gap-3 mt-1 text-[12px]" style="color: var(--nf-ink-muted);">
                <span>{{ formatDisplayTime(child.createTime) }}</span>
                <button
                  type="button"
                  class="nf-link-muted cursor-pointer"
                  @click="emit('reply', { commentId: child.commentId, nickname: child.nickname || '用户' })"
                >
                  回复
                </button>
                <button
                  v-if="canDelete(child.userId)"
                  type="button"
                  class="cursor-pointer transition-opacity hover:opacity-75"
                  style="color: var(--nf-danger);"
                  @click="handleDelete(child.commentId, true)"
                >
                  删除
                </button>
              </div>
            </div>
          </div>
        </template>

        <!-- 展开 / 加载更多 / 收起 控制条（小红书标志性短横线引导） -->
        <div class="flex items-center gap-3 pt-0.5">
          <button
            v-if="!expanded && comment.childCommentTotal > 0"
            type="button"
            class="nf-link-subtle inline-flex items-center gap-2 text-[13px] font-medium cursor-pointer"
            :disabled="loadingChildren"
            @click="expandChildren"
          >
            <span class="inline-block w-5 h-px" style="background-color: var(--nf-border);" />
            <span>
              {{
                loadingChildren
                  ? '加载回复中...'
                  : `展开 ${comment.childCommentTotal} 条回复`
              }}
            </span>
          </button>

          <button
            v-else-if="expanded && hasMoreChildren"
            type="button"
            class="nf-link-subtle inline-flex items-center gap-2 text-[13px] font-medium cursor-pointer"
            :disabled="loadingChildren"
            @click="loadMoreChildren"
          >
            <span class="inline-block w-5 h-px" style="background-color: var(--nf-border);" />
            <span>{{ loadingChildren ? '加载中...' : '展开更多回复' }}</span>
          </button>

          <button
            v-if="expanded"
            type="button"
            class="nf-link-muted text-[12px] cursor-pointer"
            @click="expanded = false"
          >
            收起
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Heart } from 'lucide-vue-next'
import type { EntityId } from '@/types/common'
import type { ChildCommentItem, CommentItem } from '@/types/comment'
import { deleteComment, getChildCommentList, likeComment, unlikeComment } from '@/api/comment'
import { useAuthStore } from '@/stores/auth'
import { useNoteModalStore } from '@/stores/noteModal'
import { useToastStore } from '@/stores/toast'
import { formatDisplayTime } from '@/utils/format'
import UserAvatar from '@/components/common/UserAvatar.vue'

const props = defineProps<{
  comment: CommentItem
  noteCreatorId?: EntityId
}>()

const emit = defineEmits<{
  reply: [target: { commentId: EntityId; nickname: string }]
  deleted: [commentId: EntityId]
}>()

const router = useRouter()
const authStore = useAuthStore()
const noteModalStore = useNoteModalStore()
const toastStore = useToastStore()

const expanded = ref(false)
const loadingChildren = ref(false)
const childComments = ref<ChildCommentItem[]>([])
const childPageNo = ref(1)
const childTotalPage = ref(1)

// 评论点赞乐观态与防连点锁
const likedMap = reactive<Record<string, boolean>>({})
const likeCountMap = reactive<Record<string, number>>({})
const likingIds = reactive(new Set<string>())

const hasChildSection = computed(
  () => props.comment.childCommentTotal > 0 || Boolean(props.comment.firstReplyComment),
)

const hasMoreChildren = computed(() => childPageNo.value < childTotalPage.value)

function canDelete(userId: EntityId) {
  return Boolean(authStore.currentUserId && authStore.currentUserId === userId)
}

function goUserProfile(userId: EntityId) {
  if (!userId) return
  noteModalStore.closeNote()
  void router.push({ name: 'profile', params: { userId } })
}

async function fetchChildPage(page: number, append: boolean) {
  loadingChildren.value = true
  try {
    const res = await getChildCommentList({
      parentCommentId: props.comment.commentId,
      pageNo: page,
    })
    const rows = res.data || []
    childComments.value = append ? [...childComments.value, ...rows] : rows
    childPageNo.value = res.pageNo || page
    childTotalPage.value = res.totalPage || 1
    expanded.value = true
  } finally {
    loadingChildren.value = false
  }
}

async function expandChildren() {
  if (childComments.value.length > 0) {
    expanded.value = true
    return
  }
  await fetchChildPage(1, false)
}

async function loadMoreChildren() {
  if (loadingChildren.value || !hasMoreChildren.value) return
  await fetchChildPage(childPageNo.value + 1, true)
}

async function toggleCommentLike(commentId: EntityId, initialCount?: number) {
  if (
    !authStore.requireLogin('登录后即可点赞评论', () => {
      void toggleCommentLike(commentId, initialCount)
    })
  ) {
    return
  }
  if (likingIds.has(commentId)) return

  const prevLiked = Boolean(likedMap[commentId])
  const baseCount =
    likeCountMap[commentId] ?? (initialCount !== undefined ? initialCount : props.comment.likeTotal)
  const nextLiked = !prevLiked

  // 乐观更新 + 防连点锁
  likingIds.add(commentId)
  likedMap[commentId] = nextLiked
  likeCountMap[commentId] = Math.max(0, baseCount + (nextLiked ? 1 : -1))

  try {
    if (nextLiked) {
      await likeComment(commentId)
    } else {
      await unlikeComment(commentId)
    }
  } catch {
    // 失败回滚
    likedMap[commentId] = prevLiked
    likeCountMap[commentId] = baseCount
  } finally {
    likingIds.delete(commentId)
  }
}

async function handleDelete(commentId: EntityId, isChild: boolean) {
  try {
    await deleteComment(commentId)
    toastStore.show('评论已删除', 'success')
    if (isChild) {
      childComments.value = childComments.value.filter((item) => item.commentId !== commentId)
    } else {
      emit('deleted', commentId)
    }
  } catch {
    // 错误已由拦截器统一提示
  }
}
</script>
