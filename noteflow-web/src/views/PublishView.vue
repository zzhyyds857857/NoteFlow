<template>
  <section class="max-w-3xl mx-auto space-y-4">
    <!-- 顶部轻导航栏：仿小红书返回胶囊 + 图文/视频模式切换 -->
    <div class="flex flex-wrap items-center justify-between gap-3">
      <button
        type="button"
        class="group inline-flex items-center gap-1.5 pl-3 pr-4 py-2 rounded-full text-[13px] font-medium cursor-pointer transition-all border shadow-[0_2px_8px_-4px_rgba(35,31,29,0.12)] hover:bg-[var(--nf-surface-subtle)] active:scale-[0.98]"
        style="background-color: var(--nf-surface); border-color: var(--nf-border); color: var(--nf-ink);"
        @click="requestExit"
      >
        <ArrowLeft
          class="w-4 h-4 transition-transform duration-150 group-hover:-translate-x-0.5"
          style="color: var(--nf-ink-secondary);"
        />
        <span>{{ isEditMode ? '返回' : '返回主页' }}</span>
      </button>

      <div class="inline-flex items-center gap-1 p-1 rounded-full" style="background-color: var(--nf-surface-subtle);">
        <button
          type="button"
          class="px-4 py-1.5 rounded-full text-[13px] cursor-pointer transition-all"
          :class="noteType === 0 ? 'font-semibold shadow-xs' : 'hover:text-[var(--nf-ink)]'"
          :style="modeStyle(noteType === 0)"
          @click="noteType = 0"
        >
          图文笔记
        </button>
        <button
          type="button"
          class="px-4 py-1.5 rounded-full text-[13px] cursor-pointer transition-all"
          :class="noteType === 1 ? 'font-semibold shadow-xs' : 'hover:text-[var(--nf-ink)]'"
          :style="modeStyle(noteType === 1)"
          @click="noteType = 1"
        >
          视频笔记
        </button>
      </div>
    </div>

    <div
      class="rounded-[24px] p-6 sm:p-8 space-y-6"
      style="background-color: var(--nf-surface); border: 1px solid var(--nf-border);"
    >
      <!-- 标题区 -->
      <div>
        <h1 class="text-[20px] font-bold tracking-tight" style="color: var(--nf-ink);">
          {{ isEditMode ? '编辑笔记' : '创作新笔记' }}
        </h1>
        <p class="text-[13px] mt-1" style="color: var(--nf-ink-muted);">
          支持上传 1–8 张实拍图片或单个视频，经 OSS 对象存储直传
        </p>
      </div>

      <div v-if="loadingEdit" class="py-12 text-center text-[13px]" style="color: var(--nf-ink-muted);">
        正在载入原笔记内容...
      </div>

      <form v-else class="space-y-6" @submit.prevent="handleSubmit">
        <!-- 图文模式：多图上传（最多 8 张） -->
        <div v-if="noteType === 0" class="space-y-2.5">
          <div class="flex items-center justify-between text-[13px]">
            <span class="font-medium" style="color: var(--nf-ink);">封面与图集（{{ imgUris.length }} / 8）</span>
            <span class="text-[12px]" style="color: var(--nf-ink-muted);">第一张将作为瀑布流封面</span>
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
          <div class="text-[13px] font-medium" style="color: var(--nf-ink);">笔记视频</div>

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
            <label class="text-[13px] font-medium" style="color: var(--nf-ink);">
              标题 <span style="color: var(--nf-like);">*</span>
            </label>
            <span class="text-[12px] tabular-nums" style="color: var(--nf-ink-muted);">{{ title.length }} / 64</span>
          </div>
          <input
            v-model="title"
            type="text"
            maxlength="64"
            placeholder="填写标题会有更多赞哦~"
            class="w-full px-4 py-3 rounded-2xl text-[15px] outline-none border border-transparent focus:border-[var(--nf-brand)] transition-colors"
            style="background-color: var(--nf-surface-subtle); color: var(--nf-ink);"
          />
        </div>

        <!-- 正文 -->
        <div>
          <label class="block text-[13px] font-medium mb-1.5" style="color: var(--nf-ink);">正文内容（可选）</label>
          <textarea
            v-model="content"
            rows="6"
            placeholder="添加正文，记录参数、地点、体验细节或灵感..."
            class="w-full px-4 py-3 rounded-2xl text-[14px] leading-[1.7] outline-none resize-y border border-transparent focus:border-[var(--nf-brand)] transition-colors"
            style="background-color: var(--nf-surface-subtle); color: var(--nf-ink);"
          />
        </div>

        <!-- 仿小红书「更多设置」区：权限设置（公开 / 仅自己可见）+ 话题 ID -->
        <div
          class="rounded-2xl p-4 sm:p-5 space-y-4"
          style="background-color: var(--nf-canvas); border: 1px solid var(--nf-border);"
        >
          <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <div>
              <div class="text-[13px] font-medium" style="color: var(--nf-ink);">权限设置</div>
              <div class="text-[12px] mt-0.5" style="color: var(--nf-ink-muted);">
                {{ visible === 1 ? '仅自己可见，不会在发现页和访客主页展示' : '公开可见，所有人均可浏览与互动' }}
              </div>
            </div>

            <div class="inline-flex items-center gap-1.5 p-1 rounded-full shrink-0" style="background-color: var(--nf-surface-subtle);">
              <button
                type="button"
                class="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-full text-[13px] cursor-pointer transition-all"
                :class="visible === 0 ? 'font-semibold shadow-xs' : 'hover:text-[var(--nf-ink)]'"
                :style="visiblePillStyle(visible === 0)"
                @click="visible = 0"
              >
                <Globe class="w-3.5 h-3.5" />
                <span>公开可见</span>
              </button>
              <button
                type="button"
                class="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-full text-[13px] cursor-pointer transition-all"
                :class="visible === 1 ? 'font-semibold shadow-xs' : 'hover:text-[var(--nf-ink)]'"
                :style="visiblePillStyle(visible === 1)"
                @click="visible = 1"
              >
                <Lock class="w-3.5 h-3.5" />
                <span>仅自己可见</span>
              </button>
            </div>
          </div>

          <div
            class="pt-3.5 border-t flex flex-wrap items-center justify-between gap-3"
            style="border-color: var(--nf-border);"
          >
            <div class="text-[13px] font-medium" style="color: var(--nf-ink);">话题 ID（可选）</div>
            <input
              v-model="topicId"
              type="text"
              inputmode="numeric"
              placeholder="如 1"
              class="w-32 px-3.5 py-1.5 rounded-full text-[13px] outline-none border border-transparent focus:border-[var(--nf-brand)] transition-colors"
              style="background-color: var(--nf-surface); border-color: var(--nf-border); color: var(--nf-ink);"
            />
          </div>
        </div>

        <!-- 底部操作栏 -->
        <div
          class="flex flex-wrap items-center justify-between gap-4 pt-4 border-t"
          style="border-color: var(--nf-border);"
        >
          <button
            v-if="!isEditMode"
            type="button"
            class="nf-link-muted text-[13px] cursor-pointer"
            @click="resetForm"
          >
            清空当前内容
          </button>
          <span v-else class="text-[12px]" style="color: var(--nf-ink-muted);">
            {{ isDirty ? '有未保存的更改' : '内容未修改' }}
          </span>

          <div class="flex items-center gap-2.5">
            <button
              type="button"
              class="px-5 py-2.5 rounded-full text-[13px] font-medium nf-btn-subtle cursor-pointer"
              @click="requestExit"
            >
              取消
            </button>
            <button
              type="submit"
              :disabled="submitting || uploadingMedia"
              class="px-7 py-2.5 rounded-full text-[13px] font-semibold nf-btn-brand cursor-pointer"
            >
              {{ submitting ? '提交中...' : isEditMode ? '保存修改' : '发布笔记' }}
            </button>
          </div>
        </div>
      </form>
    </div>

    <!-- 自定义奶油黑咖未保存修改确认弹窗 -->
    <Teleport to="body">
      <Transition
        enter-active-class="transition duration-160 ease-out"
        enter-from-class="opacity-0"
        enter-to-class="opacity-100"
        leave-active-class="transition duration-120 ease-in"
        leave-from-class="opacity-100"
        leave-to-class="opacity-0"
      >
        <div
          v-if="leaveConfirmOpen"
          class="fixed inset-0 z-[100] flex items-center justify-center p-4 bg-black/40 backdrop-blur-xs"
          @click.self="cancelLeave"
        >
          <div
            class="w-full max-w-[360px] rounded-[24px] p-6 shadow-2xl space-y-5"
            style="background-color: var(--nf-surface); border: 1px solid var(--nf-border);"
          >
            <div class="space-y-1.5">
              <h3 class="text-[17px] font-semibold" style="color: var(--nf-ink);">
                放弃未保存的修改？
              </h3>
              <p class="text-[13px] leading-relaxed" style="color: var(--nf-ink-secondary);">
                {{ isEditMode ? '当前笔记的编辑内容尚未保存，离开后修改将会丢失。' : '当前填写的笔记内容尚未发布，离开后内容将不会保留。' }}
              </p>
            </div>

            <div class="flex items-center justify-end gap-2.5 pt-1">
              <button
                type="button"
                class="px-5 py-2 rounded-full text-[13px] font-medium nf-btn-subtle cursor-pointer"
                @click="cancelLeave"
              >
                继续编辑
              </button>
              <button
                type="button"
                class="px-5 py-2 rounded-full text-[13px] font-semibold nf-btn-brand cursor-pointer"
                @click="confirmLeave"
              >
                放弃并返回
              </button>
            </div>
          </div>
        </div>
      </Transition>
    </Teleport>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter, type RouteLocationRaw } from 'vue-router'
import { ArrowLeft, Globe, Lock, Upload, Video, X } from 'lucide-vue-next'
import type { EntityId } from '@/types/common'
import type { NoteType, NoteVisible } from '@/types/note'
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
const visible = ref<NoteVisible>(0)

const uploadingMedia = ref(false)
const loadingEdit = ref(false)
const submitting = ref(false)

// 表单初始快照与未保存确认弹窗状态
const initialSnapshot = ref('')
const skipLeaveGuard = ref(false)
const leaveConfirmOpen = ref(false)
const pendingLeaveAction = ref<(() => void) | null>(null)

function buildSnapshot() {
  return JSON.stringify({
    noteType: noteType.value,
    imgUris: imgUris.value,
    videoUri: videoUri.value.trim(),
    title: title.value.trim(),
    content: content.value.trim(),
    topicId: topicId.value.trim(),
    visible: visible.value,
  })
}

const isDirty = computed(() => {
  if (loadingEdit.value) return false
  return buildSnapshot() !== initialSnapshot.value
})

function modeStyle(active: boolean) {
  return active
    ? { backgroundColor: 'var(--nf-surface)', color: 'var(--nf-ink)' }
    : { backgroundColor: 'transparent', color: 'var(--nf-ink-secondary)' }
}

function visiblePillStyle(active: boolean) {
  return active
    ? { backgroundColor: 'var(--nf-brand)', color: '#ffffff' }
    : { backgroundColor: 'transparent', color: 'var(--nf-ink-secondary)' }
}

function getFallbackRoute(): RouteLocationRaw {
  return authStore.currentUserId
    ? { name: 'profile', params: { userId: authStore.currentUserId } }
    : { name: 'discover' }
}

function performExitNavigation() {
  skipLeaveGuard.value = true
  if (window.history.length > 1) {
    router.back()
  } else {
    void router.push(getFallbackRoute())
  }
}

function requestExit() {
  if (isDirty.value) {
    pendingLeaveAction.value = performExitNavigation
    leaveConfirmOpen.value = true
    return
  }
  performExitNavigation()
}

function cancelLeave() {
  leaveConfirmOpen.value = false
  pendingLeaveAction.value = null
}

function confirmLeave() {
  const action = pendingLeaveAction.value
  leaveConfirmOpen.value = false
  pendingLeaveAction.value = null
  if (action) {
    action()
  }
}

// 拦截侧边栏/浏览器回退等路由离开行为，防止未保存修改误丢
onBeforeRouteLeave((to) => {
  if (skipLeaveGuard.value || !isDirty.value) {
    return true
  }
  pendingLeaveAction.value = () => {
    skipLeaveGuard.value = true
    void router.push(to.fullPath)
  }
  leaveConfirmOpen.value = true
  return false
})

onMounted(async () => {
  if (!authStore.isLoggedIn) {
    initialSnapshot.value = buildSnapshot()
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
      visible.value = detail.visible === 1 ? 1 : 0
    } finally {
      loadingEdit.value = false
      initialSnapshot.value = buildSnapshot()
    }
  } else {
    initialSnapshot.value = buildSnapshot()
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
  visible.value = 0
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
      visible: visible.value,
    }

    if (isEditMode.value) {
      await updateNote({ id: editNoteId.value, ...payload })
      toastStore.show('笔记已更新', 'success')
    } else {
      await publishNote(payload)
      toastStore.show('笔记发布成功', 'success')
    }

    skipLeaveGuard.value = true
    void router.push(getFallbackRoute())
  } catch {
    // 业务异常已由 Axios 拦截器统一 Toast 提示，避免控制台未捕获 Promise
  } finally {
    submitting.value = false
  }
}
</script>
