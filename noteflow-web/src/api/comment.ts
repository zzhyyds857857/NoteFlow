import { requestData, requestPage } from '@/utils/request'
import type { EntityId } from '@/types/common'
import type {
  ChildCommentItem,
  CommentItem,
  FindChildCommentListReq,
  FindCommentListReq,
  PublishCommentReq,
} from '@/types/comment'
import { toEntityId } from '@/utils/format'

function normalizeComment(item: CommentItem): CommentItem {
  return {
    ...item,
    commentId: toEntityId(item.commentId),
    userId: toEntityId(item.userId),
    likeTotal: Number(item.likeTotal ?? 0),
    childCommentTotal: Number(item.childCommentTotal ?? 0),
    firstReplyComment: item.firstReplyComment ? normalizeComment(item.firstReplyComment) : null,
  }
}

export async function getCommentList(data: FindCommentListReq) {
  const res = await requestPage<CommentItem>({
    url: '/comment/comment/list',
    method: 'POST',
    data,
    // 后端在笔记尚无评论计数行时会抛 COMMENT_NOT_FOUND，由评论区自行降级为空态
    silentError: true,
  })
  res.data = (res.data || []).map(normalizeComment)
  return res
}

export async function getChildCommentList(data: FindChildCommentListReq) {
  const res = await requestPage<ChildCommentItem>({
    url: '/comment/comment/child/list',
    method: 'POST',
    data,
  })
  res.data = (res.data || []).map((item) => ({
    ...item,
    commentId: toEntityId(item.commentId),
    userId: toEntityId(item.userId),
    replyUserId: item.replyUserId ? toEntityId(item.replyUserId) : undefined,
    likeTotal: Number(item.likeTotal ?? 0),
  }))
  return res
}

export function publishComment(data: PublishCommentReq) {
  return requestData<void>({
    url: '/comment/comment/publish',
    method: 'POST',
    data,
  })
}

export function deleteComment(commentId: EntityId) {
  return requestData<void>({
    url: '/comment/comment/delete',
    method: 'POST',
    data: { commentId },
  })
}

export function likeComment(commentId: EntityId) {
  return requestData<void>({
    url: '/comment/comment/like',
    method: 'POST',
    data: { commentId },
  })
}

export function unlikeComment(commentId: EntityId) {
  return requestData<void>({
    url: '/comment/comment/unlike',
    method: 'POST',
    data: { commentId },
  })
}
