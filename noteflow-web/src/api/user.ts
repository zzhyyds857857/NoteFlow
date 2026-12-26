import { requestData, type RequestOptions } from '@/utils/request'
import type { EntityId } from '@/types/common'
import type { UpdateUserProfileForm, UserProfile } from '@/types/user'
import { toEntityId } from '@/utils/format'

export async function getUserProfile(
  userId?: EntityId | null,
  options?: Partial<RequestOptions>,
) {
  const data = await requestData<UserProfile>({
    url: '/user/user/profile',
    method: 'POST',
    data: userId ? { userId } : {},
    ...options,
  })
  return {
    ...data,
    userId: data?.userId ? toEntityId(data.userId) : userId ? toEntityId(userId) : null,
  }
}

export function updateUserProfile(form: UpdateUserProfileForm) {
  const formData = new FormData()
  formData.append('userId', form.userId)

  if (form.avatar instanceof File) {
    formData.append('avatar', form.avatar)
  }
  if (form.backgroundImg instanceof File) {
    formData.append('backgroundImg', form.backgroundImg)
  }
  if (form.nickname?.trim()) {
    formData.append('nickname', form.nickname.trim())
  }
  if (form.noteflowId?.trim()) {
    formData.append('noteflowId', form.noteflowId.trim())
  }
  if (form.sex === 0 || form.sex === 1) {
    formData.append('sex', String(form.sex))
  }
  if (form.birthday?.trim()) {
    formData.append('birthday', form.birthday.trim())
  }
  if (form.introduction?.trim()) {
    formData.append('introduction', form.introduction.trim())
  }

  return requestData<void>({
    url: '/user/user/update',
    method: 'POST',
    data: formData,
    headers: {
      'Content-Type': 'multipart/form-data',
    },
  })
}
