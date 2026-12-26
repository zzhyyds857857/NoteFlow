/**
 * 后端所有 19 位雪花 ID / 游标统一以字符串承载，防止 JS Number 精度丢失
 */
export type EntityId = string

/**
 * 对应后端 com.zzh.framework.common.response.Response<T>
 */
export interface ApiResponse<T = unknown> {
  success: boolean
  message?: string
  errorCode?: string
  data?: T
}

/**
 * 对应后端 com.zzh.framework.common.response.PageResponse<T>
 */
export interface PageResponse<T> extends ApiResponse<T[]> {
  pageNo: number
  totalCount: number
  pageSize: number
  totalPage: number
}
