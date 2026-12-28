import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { AxiosHeaders, type AxiosAdapter, type InternalAxiosRequestConfig } from 'axios'
import { ApiError, httpClient, registerHttpHooks, requestData, requestPage } from '../request'

function createMockAdapter(
  handler: (config: InternalAxiosRequestConfig) => { status: number; data: unknown },
): AxiosAdapter {
  return async (config) => {
    const res = handler(config)
    const transformed =
      typeof res.data === 'string' && Array.isArray(config.transformResponse)
        ? config.transformResponse.reduce<unknown>(
            (acc, fn) => fn.call(config, acc, new AxiosHeaders()),
            res.data,
          )
        : res.data

    if (res.status >= 400) {
      const err: any = new Error(`Request failed with status code ${res.status}`)
      err.isAxiosError = true
      err.config = config
      err.response = { status: res.status, data: transformed, headers: {}, config, statusText: '' }
      throw err
    }

    return {
      data: transformed,
      status: res.status,
      statusText: 'OK',
      headers: {},
      config,
    }
  }
}

describe('request utils', () => {
  const originalAdapter = httpClient.defaults.adapter

  beforeEach(() => {
    vi.useFakeTimers()
    vi.setSystemTime(new Date('2026-12-28T16:00:00Z'))
    registerHttpHooks({
      getToken: () => 'demo-token',
      onUnauthorized: vi.fn(),
      onToast: vi.fn(),
    })
  })

  afterEach(() => {
    httpClient.defaults.adapter = originalAdapter
    vi.useRealTimers()
  })

  it('preserves 19-digit snowflake IDs via json-bigint and injects Bearer token', async () => {
    let capturedAuth = ''
    httpClient.defaults.adapter = createMockAdapter((config) => {
      capturedAuth = String(config.headers?.Authorization ?? '')
      return {
        status: 200,
        data: '{"success":true,"data":{"noteId":1892345678901234567,"title":"雪花精度"}}',
      }
    })

    const data = await requestData<{ noteId: string; title: string }>({
      url: '/note/detail',
      method: 'POST',
    })

    expect(capturedAuth).toBe('Bearer demo-token')
    expect(data.noteId).toBe('1892345678901234567')
    expect(typeof data.noteId).toBe('string')
  })

  it('throws ApiError on business failure and suppresses toast when silentError is true', async () => {
    const onToast = vi.fn()
    registerHttpHooks({ onToast })
    httpClient.defaults.adapter = createMockAdapter(() => ({
      status: 200,
      data: JSON.stringify({ success: false, errorCode: 'NOTE-20001', message: '笔记不存在' }),
    }))

    await expect(
      requestData({ url: '/note/detail', method: 'POST', silentError: true }),
    ).rejects.toMatchObject({
      name: 'ApiError',
      errorCode: 'NOTE-20001',
      message: '笔记不存在',
    } satisfies Partial<ApiError>)
    expect(onToast).not.toHaveBeenCalled()

    await expect(requestData({ url: '/note/detail', method: 'POST' })).rejects.toBeInstanceOf(ApiError)
    expect(onToast).toHaveBeenCalledWith('笔记不存在', 'error')
  })

  it('invokes onUnauthorized on HTTP 401 and throttles HTTP 429 rate-limit toasts', async () => {
    const onUnauthorized = vi.fn()
    const onToast = vi.fn()
    registerHttpHooks({ onUnauthorized, onToast })

    httpClient.defaults.adapter = createMockAdapter(() => ({
      status: 401,
      data: JSON.stringify({ success: false, errorCode: '401', message: '登录失效' }),
    }))
    await expect(requestData({ url: '/user/profile', method: 'POST', silentAuth: true })).rejects.toBeInstanceOf(
      ApiError,
    )
    expect(onUnauthorized).toHaveBeenCalledWith(true)

    httpClient.defaults.adapter = createMockAdapter(() => ({
      status: 429,
      data: JSON.stringify({ success: false, errorCode: '429', message: '触发限流' }),
    }))
    await expect(requestData({ url: '/note/like', method: 'POST' })).rejects.toBeInstanceOf(ApiError)
    await expect(requestData({ url: '/note/like', method: 'POST' })).rejects.toBeInstanceOf(ApiError)
    // 3.5 秒冷却窗口内只弹出一次 Toast
    expect(onToast).toHaveBeenCalledTimes(1)

    vi.advanceTimersByTime(4000)
    await expect(requestData({ url: '/note/like', method: 'POST' })).rejects.toBeInstanceOf(ApiError)
    expect(onToast).toHaveBeenCalledTimes(2)
  })

  it('unwraps PageResponse metadata cleanly', async () => {
    httpClient.defaults.adapter = createMockAdapter(() => ({
      status: 200,
      data: JSON.stringify({
        success: true,
        data: [{ id: '1' }],
        pageNo: 2,
        totalCount: 25,
        pageSize: 10,
        totalPage: 3,
      }),
    }))

    const page = await requestPage<{ id: string }>({ url: '/search/note', method: 'POST' })
    expect(page.data).toEqual([{ id: '1' }])
    expect(page.pageNo).toBe(2)
    expect(page.totalCount).toBe(25)
    expect(page.totalPage).toBe(3)
  })
})
