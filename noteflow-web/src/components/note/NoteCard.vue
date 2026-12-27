<template>
  <article
    class="nf-note-card group cursor-pointer"
    @click="emit('select', note)"
  >
    <!-- 去边框“透明画框”封面区 -->
    <div class="nf-cover-frame">
      <img
        v-if="note.cover && !coverFailed"
        :src="note.cover"
        :alt="note.title"
        loading="lazy"
        class="nf-cover-img"
        @error="coverFailed = true"
      />
      <!-- 无封面图时的暖燕麦极简占位画框 -->
      <div
        v-else
        class="aspect-[4/5] w-full p-5 flex flex-col justify-between"
        style="background: linear-gradient(160deg, #f4f0ea 0%, #eae4db 100%);"
      >
        <span
          class="self-start px-2.5 py-0.5 rounded-full text-[11px] font-medium"
          style="background-color: rgba(253, 252, 250, 0.85); color: var(--nf-ink-secondary);"
        >
          {{ note.type === 1 ? '视频笔记' : '文字笔记' }}
        </span>
        <p class="text-sm font-medium leading-relaxed line-clamp-4" style="color: var(--nf-ink);">
          <HighlightText :text="note.title" :highlighted="note.highlightTitle" />
        </p>
      </div>

      <!-- 仅自己可见（私密）角标 -->
      <div
        v-if="note.visible === 1"
        class="absolute top-3 left-3 inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-black/55 text-white text-[11px] font-medium backdrop-blur-xs"
        aria-label="仅自己可见"
      >
        <Lock class="w-3 h-3" />
        <span>私密</span>
      </div>

      <!-- 视频角标 -->
      <div
        v-if="note.type === 1"
        class="absolute top-3 right-3 w-7 h-7 rounded-full bg-black/45 text-white flex items-center justify-center backdrop-blur-xs"
        aria-label="视频笔记"
      >
        <Play class="w-3.5 h-3.5 fill-current ml-0.5" />
      </div>
    </div>

    <!-- 透明画框下方文字与互动信息（仿小红书卡片字号与无下划线 hover 反馈） -->
    <div class="pt-2.5 px-1 space-y-2">
      <h3
        class="text-[14px] font-medium leading-[1.45] line-clamp-2 transition-colors"
        style="color: var(--nf-ink);"
      >
        <HighlightText :text="note.title" :highlighted="note.highlightTitle" />
      </h3>

      <div class="flex items-center justify-between gap-2 text-[12px]">
        <div
          class="group/author flex items-center gap-1.5 min-w-0"
          @click.stop="handleAuthorClick"
        >
          <UserAvatar :src="note.avatar" :name="note.nickname || '创作者'" :size="20" />
          <span
            class="truncate transition-colors group-hover/author:text-[var(--nf-ink)]"
            style="color: var(--nf-ink-secondary);"
          >
            {{ note.nickname || 'NoteFlow 创作者' }}
          </span>
        </div>

        <div
          class="flex items-center gap-1 shrink-0 tabular-nums"
          :style="{ color: note.isLiked ? 'var(--nf-like)' : 'var(--nf-ink-secondary)' }"
        >
          <Heart class="w-3.5 h-3.5" :class="note.isLiked ? 'fill-current' : ''" />
          <span>{{ note.likeTotal ?? '0' }}</span>
        </div>
      </div>
    </div>
  </article>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { Heart, Lock, Play } from 'lucide-vue-next'
import type { NoteCardModel } from '@/types/note'
import UserAvatar from '@/components/common/UserAvatar.vue'
import HighlightText from '@/components/common/HighlightText.vue'

const props = defineProps<{
  note: NoteCardModel
}>()

const emit = defineEmits<{
  select: [note: NoteCardModel]
}>()

const router = useRouter()
const coverFailed = ref(false)

watch(
  () => props.note.cover,
  () => {
    coverFailed.value = false
  },
)

function handleAuthorClick() {
  if (!props.note.creatorId) return
  void router.push({
    name: 'profile',
    params: { userId: props.note.creatorId },
  })
}
</script>
