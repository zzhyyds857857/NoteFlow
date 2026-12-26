import type { EntityId } from './common'

/** 性别枚举：0=女，1=男 */
export type UserSex = 0 | 1

export interface UserProfile {
  userId?: EntityId | null
  avatar?: string
  nickname?: string
  noteflowId?: string
  sex?: UserSex | null
  age?: number | null
  introduction?: string
  followingTotal?: string
  fansTotal?: string
  likeAndCollectTotal?: string
  noteTotal?: string
  likeTotal?: string
  collectTotal?: string
}

export interface UpdateUserProfileForm {
  userId: EntityId
  avatar?: File | null
  nickname?: string
  noteflowId?: string
  sex?: UserSex | null
  birthday?: string
  introduction?: string
  backgroundImg?: File | null
}
