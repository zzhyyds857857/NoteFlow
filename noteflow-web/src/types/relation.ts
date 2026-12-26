import type { EntityId } from './common'

export interface FollowingUserItem {
  userId: EntityId
  avatar?: string
  nickname?: string
  introduction?: string
}

export interface FansUserItem {
  userId: EntityId
  avatar?: string
  nickname?: string
  fansTotal?: number | string
  noteTotal?: number | string
}
