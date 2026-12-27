import type { EntityId } from './common'

/** 笔记类型：0=图文，1=视频 */
export type NoteType = 0 | 1

/** 笔记可见范围：0=公开，1=仅自己可见 */
export type NoteVisible = 0 | 1

export interface NoteDetail {
  id: EntityId
  type: NoteType
  title: string
  content?: string | null
  imgUris?: string[] | null
  videoUri?: string | null
  topicId?: EntityId | null
  topicName?: string | null
  creatorId: EntityId
  creatorName?: string
  avatar?: string
  updateTime?: string
  visible: NoteVisible
}

export interface PublishNoteReq {
  type: NoteType
  imgUris?: string[]
  videoUri?: string
  title: string
  content?: string
  topicId?: EntityId
  visible?: NoteVisible
}

export interface UpdateNoteReq extends PublishNoteReq {
  id: EntityId
}

export interface TopNoteReq {
  id: EntityId
  isTop: boolean
}

export interface NoteLikeCollectStatus {
  noteId: EntityId
  isLiked: boolean
  isCollected: boolean
}

export interface PublishedNoteItem {
  noteId: EntityId
  type: NoteType
  cover?: string
  videoUri?: string
  title: string
  creatorId: EntityId
  nickname?: string
  avatar?: string
  likeTotal?: string
  isLiked?: boolean
  visible?: NoteVisible
}

export interface PublishedNoteListRsp {
  notes: PublishedNoteItem[]
  nextCursor: EntityId | null
}

/**
 * 瀑布流卡片统一渲染模型（同时适配发现搜索流与个人主页游标流）
 */
export interface NoteCardModel {
  noteId: EntityId
  title: string
  highlightTitle?: string | null
  cover?: string
  videoUri?: string
  type?: NoteType
  avatar?: string
  nickname?: string
  creatorId?: EntityId
  likeTotal?: string
  commentTotal?: string
  collectTotal?: string
  updateTime?: string
  isLiked?: boolean
  visible?: NoteVisible
}
