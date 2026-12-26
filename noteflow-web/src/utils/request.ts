import axios, { AxiosError, type AxiosRequestConfig, type InternalAxiosRequestConfig } from 'axios'
import JSONBig from 'json-bigint'
import type { ApiResponse, PageResponse } from '@/types/common'

/**
 * 全局 json-bigint 解析器：将超出 JS 安全整数范围的 19 位雪花 Long 自动存为字符串
 */
const jsonBigParser = JSONBig({ storeAsString: true })

/**
 * 扩展 Axios 请求配置，支持静默错误处理与跳过自动弹登录
 */
export interface RequestOptions extends AxiosRequestConfig {
  /** 为 true 时不自动弹出错误 Toast，由调用方自行降级处理（如评论空计数） */
  silentError?: boolean
  /** 为 true 时遇到 401 仅清理失效登录态，不主动唤起登录弹窗 */
  silentAuth?: boolean
}

/**
 * 统一结构化接口异常
 */
export class ApiError extends Error {
  readonly errorCode?: string
  readonly httpStatus?: number

  constructor(message: string, errorCode?: string, httpStatus?: number) {
    super(message)
    this.name = 'ApiError'
    this.errorCode = errorCode
    this.httpStatus = httpStatus
  }
}

/**
 * 由应用启动阶段注入的钩子，避免 request.ts 与 Pinia Store 产生循环依赖
 */
interface HttpHooks {
  getToken: () => string
  onUnauthorized: (silentAuth?: boolean) => void
  onToast: (message: string, tone?: 'default' | 'warning' | 'error' | 'success') => void
}

const hooks: HttpHooks = {
  getToken: () => localStorage.getItem('noteflow_token') || '',
  onUnauthorized: () => undefined,
  onToast: () => undefined,
}

export function registerHttpHooks(nextHooks: Partial<HttpHooks>) {
  Object.assign(hooks, nextHooks)
}

/** 网关 429 限流提示退避冷却时间戳，防止并发请求触发刷屏 */
let lastRateLimitToastAt = 0
const RATE_LIMIT_COOLDOWN_MS = 3500

function notifyRateLimit(message?: string) {
  const now = Date.now()
  if (now - lastRateLimitToastAt < RATE_LIMIT_COOLDOWN_MS) return
  lastRateLimitToastAt = now
  hooks.onToast(
    `${message || '请求过于频繁，请稍后再试'}（已触发网关限流，建议 3 秒后重试）`,
    'warning',
  )
}

export const httpClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 15000,
  // 覆盖默认 JSON.parse，确保全链路 19 位雪花 ID 零精度丢失
  transformResponse: [
    (rawData: unknown) => {
      if (typeof rawData !== 'string') return rawData
      const trimmed = rawData.trim()
      if (!trimmed) return rawData
      try {
        return jsonBigParser.parse(trimmed)
      } catch {
        return rawData
      }
    },
  ],
})

// 请求拦截器：自动透传 Sa-Token Bearer 令牌
httpClient.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const token = hooks.getToken()
  if (token) {
    config.headers = config.headers || {}
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// 响应拦截器：统一处理 HTTP 401/429 与业务异常
httpClient.interceptors.response.use(
  (response) => {
    const options = response.config as RequestOptions
    const payload = response.data as ApiResponse<unknown> | undefined

    if (payload && typeof payload === 'object' && 'success' in payload && payload.success === false) {
      const code = payload.errorCode
      const msg = payload.message || '请求处理失败'

      if (code === '401' || code === 'UNAUTHORIZED') {
        hooks.onUnauthorized(options.silentAuth)
      } else if (code === '429') {
        notifyRateLimit(msg)
      } else if (!options.silentError) {
        hooks.onToast(msg, 'error')
      }

      return Promise.reject(new ApiError(msg, code, response.status))
    }

    return response
  },
  (error: AxiosError<ApiResponse<unknown>>) => {
    const options = (error.config || {}) as RequestOptions
    const status = error.response?.status
    const payload = error.response?.data

    if (status === 401) {
      const msg = payload?.message || '登录已失效，请重新登录'
      hooks.onUnauthorized(options.silentAuth)
      return Promise.reject(new ApiError(msg, payload?.errorCode || '401', 401))
    }

    if (status === 429) {
      const msg = payload?.message || '请求过于频繁，请稍后再试'
      notifyRateLimit(msg)
      return Promise.reject(new ApiError(msg, payload?.errorCode || '429', 429))
    }

    const fallbackMsg =
      payload?.message ||
      (error.code === 'ECONNABORTED' ? '请求超时，请检查网关与后端服务状态' : '网络连接异常，请稍后重试')

    if (!options.silentError) {
      hooks.onToast(fallbackMsg, 'error')
    }

    return Promise.reject(new ApiError(fallbackMsg, payload?.errorCode, status))
  },
)

/**
 * 请求并解包标准 Response<T> 中的 data
 */
export async function requestData<T = void>(config: RequestOptions): Promise<T> {
  const response = await httpClient.request<ApiResponse<T>>(config)
  return response.data?.data as T
}

/**
 * 请求并解包分页响应 PageResponse<T>（保留 pageNo / totalCount / pageSize / totalPage）
 */
export async function requestPage<T>(config: RequestOptions): Promise<PageResponse<T>> {
  const response = await httpClient.request<PageResponse<T>>(config)
  const body = response.data
  return {
    success: body?.success ?? true,
    message: body?.message,
    errorCode: body?.errorCode,
    data: Array.isArray(body?.data) ? body.data : [],
    pageNo: Number(body?.pageNo ?? 1),
    totalCount: Number(body?.totalCount ?? 0),
    pageSize: Number(body?.pageSize ?? 10),
    totalPage: Number(body?.totalPage ?? 0),
  }
}
