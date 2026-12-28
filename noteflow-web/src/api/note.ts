import { requestData, type RequestOptions } from '@/utils/request'
import type { EntityId } from '@/types/common'
import type {
  NoteDetail,
  NoteLikeCollectStatus,
  PublishedNoteListRsp,
  PublishNoteReq,
  TopNoteReq,
  UpdateNoteReq,
} from '@/types/note'
import { toEntityId } from '@/utils/format'

export async function getNoteDetail(id: EntityId) {
  const detail = await requestData<NoteDetail>({
    url: '/note/note/detail',
    method: 'POST',
    data: { id },
  })
  return {
    ...detail,
    id: toEntityId(detail.id),
    creatorId: toEntityId(detail.creatorId),
    topicId: detail.topicId ? toEntityId(detail.topicId) : null,
  }
}

export function publishNote(data: PublishNoteReq) {
  return requestData<void>({
    url: '/note/note/publish',
    method: 'POST',
    data,
  })
}

export function updateNote(data: UpdateNoteReq) {
  return requestData<void>({
    url: '/note/note/update',
    method: 'POST',
    data,
  })
}

export function deleteNote(id: EntityId) {
  return requestData<void>({
    url: '/note/note/delete',
    method: 'POST',
    data: { id },
  })
}

export function setNoteVisibleOnlyMe(id: EntityId) {
  return requestData<void>({
    url: '/note/note/visible/onlyme',
    method: 'POST',
    data: { id },
  })
}

export function setNoteVisiblePublic(id: EntityId) {
  return requestData<void>({
    url: '/note/note/visible/public',
    method: 'POST',
    data: { id },
  })
}

export function setNoteTop(data: TopNoteReq) {
  return requestData<void>({
    url: '/note/note/top',
    method: 'POST',
    data,
  })
}

export function likeNote(id: EntityId) {
  return requestData<void>({
    url: '/note/note/like',
    method: 'POST',
    data: { id },
  })
}

export function unlikeNote(id: EntityId) {
  return requestData<void>({
    url: '/note/note/unlike',
    method: 'POST',
    data: { id },
  })
}

export function collectNote(id: EntityId) {
  return requestData<void>({
    url: '/note/note/collect',
    method: 'POST',
    data: { id },
  })
}

export function uncollectNote(id: EntityId) {
  return requestData<void>({
    url: '/note/note/uncollect',
    method: 'POST',
    data: { id },
  })
}

export async function getNoteLikeAndCollectStatus(
  noteId: EntityId,
  options?: Partial<RequestOptions>,
) {
  const status = await requestData<NoteLikeCollectStatus>({
    url: '/note/note/isLikedAndCollectedData',
    method: 'POST',
    data: { noteId },
    silentAuth: true,
    silentError: true,
    ...options,
  })
  return {
    noteId: toEntityId(status?.noteId ?? noteId),
    isLiked: Boolean(status?.isLiked),
    isCollected: Boolean(status?.isCollected),
  }
}

async function fetchCursorNoteList(
  url: string,
  userId: EntityId,
  cursor?: EntityId | null,
) {
  const res = await requestData<PublishedNoteListRsp>({
    url,
    method: 'POST',
    data: {
      userId,
      cursor: cursor || undefined,
    },
  })
  return {
    notes: (res?.notes || []).map((item) => ({
      ...item,
      noteId: toEntityId(item.noteId),
      creatorId: toEntityId(item.creatorId),
    })),
    nextCursor: res?.nextCursor ? toEntityId(res.nextCursor) : null,
  }
}

export function getPublishedNoteList(userId: EntityId, cursor?: EntityId | null) {
  return fetchCursorNoteList('/note/note/published/list', userId, cursor)
}

export function getCollectedNoteList(userId: EntityId, cursor?: EntityId | null) {
  return fetchCursorNoteList('/note/note/collected/list', userId, cursor)
}

export function getLikedNoteList(userId: EntityId, cursor?: EntityId | null) {
  return fetchCursorNoteList('/note/note/liked/list', userId, cursor)
}
