import type { EntityId } from './common'

export interface CommentItem {
  commentId: EntityId
  userId: EntityId
  avatar?: string
  nickname?: string
  content?: string
  imageUrl?: string
  createTime?: string
  likeTotal: number
  childCommentTotal: number
  firstReplyComment?: CommentItem | null
  heat?: number
}

export interface ChildCommentItem {
  commentId: EntityId
  userId: EntityId
  avatar?: string
  nickname?: string
  content?: string
  imageUrl?: string
  createTime?: string
  likeTotal: number
  replyUserName?: string
  replyUserId?: EntityId
}

export interface PublishCommentReq {
  noteId: EntityId
  content?: string
  imageUrl?: string
  replyCommentId?: EntityId
}

export interface FindCommentListReq {
  noteId: EntityId
  pageNo: number
}

export interface FindChildCommentListReq {
  parentCommentId: EntityId
  pageNo: number
}
