import { defineStore } from 'pinia'
import { ref } from 'vue'
import type { EntityId } from '@/types/common'
import type { NoteCardModel, NoteVisible } from '@/types/note'

export interface NoteSyncPatch {
  noteId: EntityId
  deleted?: boolean
  likeDelta?: number
  isLiked?: boolean
  isCollected?: boolean
  visible?: NoteVisible
}

/**
 * 全局笔记详情弹窗协调器：
 * 任意列表页点击卡片即可唤起详情弹窗，并在点赞/删除后通知列表轻量同步
 */
export const useNoteModalStore = defineStore('noteModal', () => {
  const open = ref(false)
  const activeNoteId = ref<EntityId>('')
  const previewCard = ref<NoteCardModel | null>(null)
  const lastSyncEvent = ref<(NoteSyncPatch & { seq: number }) | null>(null)
  let seq = 1

  function openNote(noteId: EntityId, card?: NoteCardModel) {
    activeNoteId.value = noteId
    previewCard.value = card || null
    open.value = true
  }

  function closeNote() {
    open.value = false
  }

  function emitSync(patch: NoteSyncPatch) {
    lastSyncEvent.value = { ...patch, seq: seq++ }
  }

  return {
    open,
    activeNoteId,
    previewCard,
    lastSyncEvent,
    openNote,
    closeNote,
    emitSync,
  }
})
