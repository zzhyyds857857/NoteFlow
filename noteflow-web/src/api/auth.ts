import { requestData } from '@/utils/request'
import type { SendVerificationCodeReq, UpdatePasswordReq, UserLoginReq } from '@/types/auth'

export function sendVerificationCode(data: SendVerificationCodeReq) {
  return requestData<void>({
    url: '/auth/verification/code/send',
    method: 'POST',
    data,
  })
}

export function loginOrRegister(data: UserLoginReq) {
  return requestData<string>({
    url: '/auth/login',
    method: 'POST',
    data,
  })
}

export function logoutAccount() {
  return requestData<void>({
    url: '/auth/logout',
    method: 'POST',
    silentError: true,
    silentAuth: true,
  })
}

export function updateAccountPassword(data: UpdatePasswordReq) {
  return requestData<void>({
    url: '/auth/password/update',
    method: 'POST',
    data,
  })
}
