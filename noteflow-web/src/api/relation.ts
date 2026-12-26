import { requestData, requestPage } from '@/utils/request'
import type { EntityId } from '@/types/common'
import type { FansUserItem, FollowingUserItem } from '@/types/relation'
import { toEntityId } from '@/utils/format'

export function followUser(followUserId: EntityId) {
  return requestData<void>({
    url: '/relation/relation/follow',
    method: 'POST',
    data: { followUserId },
  })
}

export function unfollowUser(unfollowUserId: EntityId) {
  return requestData<void>({
    url: '/relation/relation/unfollow',
    method: 'POST',
    data: { unfollowUserId },
  })
}

export async function getFollowingList(userId: EntityId, pageNo: number) {
  const res = await requestPage<FollowingUserItem>({
    url: '/relation/relation/following/list',
    method: 'POST',
    data: { userId, pageNo },
  })
  res.data = (res.data || []).map((item) => ({
    ...item,
    userId: toEntityId(item.userId),
  }))
  return res
}

export async function getFansList(userId: EntityId, pageNo: number) {
  const res = await requestPage<FansUserItem>({
    url: '/relation/relation/fans/list',
    method: 'POST',
    data: { userId, pageNo },
  })
  res.data = (res.data || []).map((item) => ({
    ...item,
    userId: toEntityId(item.userId),
  }))
  return res
}
