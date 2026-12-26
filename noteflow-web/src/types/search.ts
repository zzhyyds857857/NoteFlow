import type { EntityId } from './common'

/** 笔记类型过滤：null=综合，0=图文，1=视频 */
export type NoteTypeFilter = 0 | 1 | null

/** 排序：null=综合推荐，0=最新，1=最多点赞，2=最多评论，3=最多收藏 */
export type NoteSortType = 0 | 1 | 2 | 3 | null

/** 发布时间范围：null=不限，0=一天内，1=一周内，2=半年内 */
export type PublishTimeRange = 0 | 1 | 2 | null

export interface SearchNoteReq {
  keyword?: string
  pageNo: number
  type?: NoteTypeFilter
  sort?: NoteSortType
  publishTimeRange?: PublishTimeRange
}

export interface SearchNoteItem {
  noteId: EntityId
  cover?: string
  title: string
  highlightTitle?: string | null
  avatar?: string
  nickname?: string
  updateTime?: string
  likeTotal?: string
  commentTotal?: string
  collectTotal?: string
}

export interface SearchUserReq {
  keyword: string
  pageNo: number
}

export interface SearchUserItem {
  userId: EntityId
  nickname: string
  avatar?: string
  noteflowId?: string
  noteTotal?: number
  fansTotal?: string
  highlightNickname?: string | null
}
