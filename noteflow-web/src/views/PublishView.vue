<template>
  <section class="max-w-3xl mx-auto">
    <div
      class="rounded-[24px] p-6 sm:p-8 space-y-6"
      style="background-color: var(--nf-surface); border: 1px solid var(--nf-border);"
    >
      <!-- 标题与类型切换 -->
      <div class="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 class="text-lg font-bold">{{ isEditMode ? '编辑笔记' : '创作新笔记' }}</h1>
          <p class="text-xs mt-1" style="color: var(--nf-ink-muted);">
            支持上传 1–8 张实拍图片或单个视频，经 OSS 对象存储直传
          </p>
        </div>

        <div class="inline-flex items-center gap-1 p-1 rounded-full" style="background-color: var(--nf-surface-subtle);">
          <button
            type="button"
            class="px-4 py-1.5 rounded-full text-xs cursor-pointer transition-all"
            :class="noteType === 0 ? 'font-semibold shadow-xs' : ''"
            :style="modeStyle(noteType === 0)"
            @click="noteType = 0"
          >
            图文笔记
          </button>
          <button
            type="button"
            class="px-4 py-1.5 rounded-full text-xs cursor-pointer transition-all"
            :class="noteType === 1 ? 'font-semibold shadow-xs' : ''"
            :style="modeStyle(noteType === 1)"
            @click="noteType = 1"
          >
            视频笔记
          </button>
        </div>
      </div>

      <div v-if="loadingEdit" class="py-12 text-center text-xs" style="color: var(--nf-ink-muted);">
        正在载入原笔记内容...
      </div>

      <form v-else class="space-y-5" @submit.prevent="handleSubmit">
        <!-- 图文模式：多图上传（最多 8 张） -->
        <div v-if="noteType === 0" class="space-y-2.5">
          <div class="flex items-center justify-between text-xs">
            <span class="font-medium" style="color: var(--nf-ink-secondary);">封面与图集（{{ imgUris.length }} / 8）</span>
            <span style="color: var(--nf-ink-muted);">第一张将作为瀑布流封面</span>
          </div>

          <div class="grid grid-cols-3 sm:grid-cols-4 gap-3">
            <div
              v-for="(uri, idx) in imgUris"
              :key="`${uri}-${idx}`"
              class="aspect-square rounded-2xl overflow-hidden relative group"
              style="background-color: var(--nf-surface-subtle);"
            >
              <img :src="uri" :alt="`图片 ${idx + 1}`" class="w-full h-full object-cover" />
              <span
                v-if="idx === 0"
                class="absolute top-2 left-2 px-2 py-0.5 rounded-full text-[10px] font-medium bg-black/60 text-white"
              >
                封面
              </span>
              <button
                type="button"
                class="absolute top-2 right-2 w-6 h-6 rounded-full bg-black/55 hover:bg-black/75 text-white flex items-center justify-center opacity-0 group-hover:opacity-100 transition-opacity cursor-pointer"
                aria-label="移除图片"
                @click="removeImage(idx)"
              >
                <X class="w-3.5 h-3.5" />
              </button>
            </div>

            <label
              v-if="imgUris.length < 8"
              class="aspect-square rounded-2xl border-2 border-dashed flex flex-col items-center justify-center gap-1.5 cursor-pointer transition-colors hover:bg-[var(--nf-surface-subtle)]"
              style="border-color: var(--nf-border); color: var(--nf-ink-muted);"
            >
              <Upload class="w-5 h-5" />
              <span class="text-xs">{{ uploadingMedia ? '上传中...' : '添加图片' }}</span>
              <input
                type="file"
                accept="image/*"
                multiple
                class="hidden"
                :disabled="uploadingMedia"
                @change="handleImageUpload"
              />
            </label>
          </div>
        </div>

        <!-- 视频模式：单个视频上传与预览 -->
        <div v-else class="space-y-2.5">
          <div class="text-xs font-medium" style="color: var(--nf-ink-secondary);">笔记视频</div>

          <div
            v-if="videoUri"
            class="rounded-2xl overflow-hidden relative bg-black"
          >
            <video :src="videoUri" controls class="w-full max-h-80 object-contain" />
            <button
              type="button"
              class="absolute top-3 right-3 px-3 py-1 rounded-full text-xs bg-black/60 text-white hover:bg-black/80 cursor-pointer"
              @click="videoUri = ''"
            >
              重新上传
            </button>
          </div>

          <label
            v-else
            class="h-44 rounded-2xl border-2 border-dashed flex flex-col items-center justify-center gap-2 cursor-pointer transition-colors hover:bg-[var(--nf-surface-subtle)]"
            style="border-color: var(--nf-border); color: var(--nf-ink-muted);"
          >
            <Video class="w-6 h-6" />
            <span class="text-xs">{{ uploadingMedia ? '视频上传中，请稍候...' : '点击选择本地视频文件（MP4 / WebM）' }}</span>
            <input
              type="file"
              accept="video/*"
              class="hidden"
              :disabled="uploadingMedia"
              @change="handleVideoUpload"
            />
          </label>
        </div>

        <!-- 标题 -->
        <div>
          <div class="flex items-center justify-between mb-1.5">
            <label class="text-xs font-medium" style="color: var(--nf-ink-secondary);">
              标题 <span style="color: var(--nf-like);">*</span>
            </label>
            <span class="text-[11px] tabular-nums" style="color: var(--nf-ink-muted);">{{ title.length }} / 64</span>
          </div>
          <input
            v-model="title"
            type="text"
            maxlength="64"
            placeholder="写一个清晰、有画面感的标题"
            class="w-full px-4 py-3 rounded-2xl text-sm outline-none border border-transparent focus:border-[var(--nf-brand)] transition-colors"
            style="background-color: var(--nf-surface-subtle); color: var(--nf-ink);"
          />
        </div>

        <!-- 正文 -->
        <div>
          <label class="block text-xs font-medium mb-1.5" style="color: var(--nf-ink-secondary);">正文内容（可选）</label>
          <textarea
            v-model="content"
            rows="6"
            placeholder="记录参数、地点、体验细节或灵感..."
            class="w-full px-4 py-3 rounded-2xl text-sm outline-none resize-y border border-transparent focus:border-[var(--nf-brand)] transition-colors"
            style="background-color: var(--nf-surface-subtle); color: var(--nf-ink);"
          />
        </div>

        <!-- 底部话题 ID 与提交 -->
        <div
          class="flex flex-wrap items-center justify-between gap-4 pt-4 border-t"
          style="border-color: var(--nf-border);"
        >
          <div class="flex items-center gap-2 text-xs">
            <span style="color: var(--nf-ink-secondary);">话题 ID（可选）：</span>
            <input
              v-model="topicId"
              type="text"
              inputmode="numeric"
              placeholder="如 1"
              class="w-28 px-3 py-1.5 rounded-full text-xs outline-none border border-transparent focus:border-[var(--nf-brand)]"
              style="background-color: var(--nf-surface-subtle); color: var(--nf-ink);"
            />
          </div>

          <div class="flex items-center gap-2.5">
            <button
              type="button"
              class="px-5 py-2 rounded-full text-xs font-medium nf-btn-subtle cursor-pointer"
              @click="resetForm"
            >
              清空
            </button>
            <button
              type="submit"
              :disabled="submitting || uploadingMedia"
              class="px-7 py-2.5 rounded-full text-xs font-semibold nf-btn-brand cursor-pointer"
            >
              {{ submitting ? '提交中...' : isEditMode ? '保存修改' : '发布笔记' }}
            </button>
          </div>
        </div>
      </form>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Upload, Video, X } from 'lucide-vue-next'
import type { EntityId } from '@/types/common'
import type { NoteType } from '@/types/note'
import { getNoteDetail, publishNote, updateNote } from '@/api/note'
import { uploadFile } from '@/api/oss'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const toastStore = useToastStore()

const editNoteId = computed<EntityId>(() =>
  typeof route.query.edit === 'string' ? route.query.edit : '',
)
const isEditMode = computed(() => Boolean(editNoteId.value))

const noteType = ref<NoteType>(0)
const imgUris = ref<string[]>([])
const videoUri = ref('')
const title = ref('')
const content = ref('')
const topicId = ref('')
const uploadingMedia = ref(false)
const loadingEdit = ref(false)
const submitting = ref(false)

function modeStyle(active: boolean) {
  return active
    ? { backgroundColor: 'var(--nf-surface)', color: 'var(--nf-ink)' }
    : { backgroundColor: 'transparent', color: 'var(--nf-ink-secondary)' }
}

onMounted(async () => {
  if (!authStore.isLoggedIn) {
    authStore.openAuthModal('请先登录后再创作或编辑笔记')
    return
  }

  if (editNoteId.value) {
    loadingEdit.value = true
    try {
      const detail = await getNoteDetail(editNoteId.value)
      noteType.value = detail.type === 1 ? 1 : 0
      imgUris.value = detail.imgUris ? [...detail.imgUris] : []
      videoUri.value = detail.videoUri || ''
      title.value = detail.title || ''
      content.value = detail.content || ''
      topicId.value = detail.topicId || ''
    } finally {
      loadingEdit.value = false
    }
  }
})

async function handleImageUpload(event: Event) {
  const input = event.target as HTMLInputElement
  const files = Array.from(input.files || [])
  input.value = ''
  if (files.length === 0) return

  const remain = 8 - imgUris.value.length
  const picked = files.slice(0, remain)
  if (files.length > remain) {
    toastStore.show(`最多上传 8 张图片，已自动选取前 ${remain} 张`, 'warning')
  }

  uploadingMedia.value = true
  try {
    for (const file of picked) {
      const url = await uploadFile(file)
      if (url) imgUris.value.push(url)
    }
    toastStore.show('图片上传成功', 'success')
  } catch {
    // 业务/存储异常已由 Axios 拦截器统一 Toast 提示
  } finally {
    uploadingMedia.value = false
  }
}

async function handleVideoUpload(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return

  uploadingMedia.value = true
  try {
    const url = await uploadFile(file)
    if (url) {
      videoUri.value = url
      toastStore.show('视频上传成功', 'success')
    }
  } catch {
    // 业务/存储异常已由 Axios 拦截器统一 Toast 提示
  } finally {
    uploadingMedia.value = false
  }
}

function removeImage(index: number) {
  imgUris.value.splice(index, 1)
}

function resetForm() {
  imgUris.value = []
  videoUri.value = ''
  title.value = ''
  content.value = ''
  topicId.value = ''
}

async function handleSubmit() {
  if (!authStore.requireLogin('登录后即可发布笔记')) return

  const cleanTitle = title.value.trim()
  if (!cleanTitle) {
    toastStore.show('请填写笔记标题', 'warning')
    return
  }

  if (noteType.value === 0 && imgUris.value.length === 0) {
    toastStore.show('图文笔记至少需要上传 1 张图片', 'warning')
    return
  }

  if (noteType.value === 1 && !videoUri.value.trim()) {
    toastStore.show('视频笔记需要上传视频文件', 'warning')
    return
  }

  const cleanTopicId = topicId.value.trim()
  if (cleanTopicId && !/^\d+$/.test(cleanTopicId)) {
    toastStore.show('话题 ID 需为纯数字', 'warning')
    return
  }

  submitting.value = true
  try {
    const payload = {
      type: noteType.value,
      imgUris: noteType.value === 0 ? imgUris.value : undefined,
      videoUri: noteType.value === 1 ? videoUri.value : undefined,
      title: cleanTitle,
      content: content.value.trim() || undefined,
      topicId: cleanTopicId || undefined,
    }

    if (isEditMode.value) {
      await updateNote({ id: editNoteId.value, ...payload })
      toastStore.show('笔记已更新', 'success')
    } else {
      await publishNote(payload)
      toastStore.show('笔记发布成功', 'success')
    }

    void router.push(
      authStore.currentUserId
        ? { name: 'profile', params: { userId: authStore.currentUserId } }
        : { name: 'discover' },
    )
  } catch {
    // 业务异常已由 Axios 拦截器统一 Toast 提示，避免控制台未捕获 Promise
  } finally {
    submitting.value = false
  }
}
</script>
