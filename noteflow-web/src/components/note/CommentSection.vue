<template>
  <div class="space-y-4">
    <div class="flex items-center justify-between">
      <h4 class="text-[13px] font-normal" style="color: var(--nf-ink-muted);">
        {{ totalCount > 0 ? `共 ${totalCount} 条评论` : '评论区' }}
      </h4>
      <button
        type="button"
        class="nf-link-muted px-2 py-0.5 rounded-full text-[12px] cursor-pointer hover:bg-[var(--nf-surface-subtle)] transition-colors"
        :disabled="loading"
        @click="refreshComments"
      >
        刷新
      </button>
    </div>

    <!-- 骨架 / 加载态 -->
    <div v-if="loading && comments.length === 0" class="py-6 text-center text-xs" style="color: var(--nf-ink-muted);">
      正在加载评论...
    </div>

    <!-- 空态 -->
    <div
      v-else-if="comments.length === 0"
      class="py-8 text-center text-xs rounded-2xl"
      style="background-color: var(--nf-surface-subtle); color: var(--nf-ink-muted);"
    >
      还没有人留言，来写下第一条看法吧
    </div>

    <!-- 一级评论列表 -->
    <div v-else class="space-y-5">
      <CommentItem
        v-for="item in comments"
        :key="item.commentId"
        :comment="item"
        :note-creator-id="noteCreatorId"
        @reply="emit('reply', $event)"
        @deleted="handleCommentDeleted"
      />

      <div v-if="hasMore" class="text-center pt-1">
        <button
          type="button"
          class="px-4 py-1.5 rounded-full text-xs font-medium nf-btn-subtle cursor-pointer"
          :disabled="loadingMore"
          @click="loadMore"
        >
          {{ loadingMore ? '加载中...' : '加载更多评论' }}
        </button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import type { EntityId } from '@/types/common'
import type { CommentItem as CommentModel } from '@/types/comment'
import { getCommentList } from '@/api/comment'
import CommentItem from './CommentItem.vue'

const props = defineProps<{
  noteId: EntityId
  noteCreatorId?: EntityId
}>()

const emit = defineEmits<{
  reply: [target: { commentId: EntityId; nickname: string }]
}>()

const comments = ref<CommentModel[]>([])
const totalCount = ref(0)
const pageNo = ref(1)
const totalPage = ref(1)
const loading = ref(false)
const loadingMore = ref(false)

const hasMore = computed(() => pageNo.value < totalPage.value)

async function fetchPage(page: number, append: boolean) {
  if (!props.noteId) return
  if (append) {
    loadingMore.value = true
  } else {
    loading.value = true
  }

  try {
    const res = await getCommentList({
      noteId: props.noteId,
      pageNo: page,
    })
    const rows = res.data || []
    comments.value = append ? [...comments.value, ...rows] : rows
    totalCount.value = res.totalCount || rows.length
    pageNo.value = res.pageNo || page
    totalPage.value = res.totalPage || 1
  } catch {
    // 后端在笔记尚无评论计数行时会抛 COMMENT_NOT_FOUND，按空态降级不阻断阅读
    if (!append) {
      comments.value = []
      totalCount.value = 0
      pageNo.value = 1
      totalPage.value = 1
    }
  } finally {
    loading.value = false
    loadingMore.value = false
  }
}

async function refreshComments() {
  await fetchPage(1, false)
}

async function loadMore() {
  if (loadingMore.value || !hasMore.value) return
  await fetchPage(pageNo.value + 1, true)
}

function handleCommentDeleted(commentId: EntityId) {
  comments.value = comments.value.filter((item) => item.commentId !== commentId)
  totalCount.value = Math.max(0, totalCount.value - 1)
}

watch(
  () => props.noteId,
  (nextId) => {
    if (nextId) {
      void fetchPage(1, false)
    } else {
      comments.value = []
      totalCount.value = 0
    }
  },
  { immediate: true },
)

defineExpose({
  refreshComments,
})
</script>
