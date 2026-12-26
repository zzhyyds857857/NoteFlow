/**
 * 对应后端 LoginTypeEnum：1=验证码登录，2=密码登录
 */
export type LoginType = 1 | 2

export interface SendVerificationCodeReq {
  phone: string
}

export interface UserLoginReq {
  phone: string
  code?: string
  password?: string
  type: LoginType
}

export interface UpdatePasswordReq {
  newPassword: string
}
