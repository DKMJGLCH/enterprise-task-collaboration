import axios, { AxiosError, type AxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'
import type { ApiResponse } from '@/types'

export const TOKEN_KEY = 'taskflow_token'
const API_BASE = import.meta.env.VITE_API_BASE_URL || '/api'

export class ApiError extends Error {
  status?: number

  constructor(message: string, status?: number) {
    super(message)
    this.name = 'ApiError'
    this.status = status
  }
}

export const http = axios.create({
  baseURL: API_BASE,
  timeout: 30000,
})

http.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (response) => response,
  (error: AxiosError<ApiResponse<unknown>>) => {
    const status = error.response?.status
    const requestUrl = error.config?.url || ''
    const isLoginRequest = requestUrl.includes('/auth/login')
    let message =
      error.response?.data?.message ||
      (status === 403
        ? '没有权限执行此操作'
        : status === 401
          ? '登录已失效，请重新登录'
          : status === 413
            ? '文件大小超出限制'
            : error.code === 'ECONNABORTED'
              ? '请求超时，请稍后重试'
              : '网络异常，请检查服务是否可用')

    if (status === 401 && !isLoginRequest) {
      message = '登录已失效，请重新登录'
      localStorage.removeItem(TOKEN_KEY)
      if (!window.location.pathname.startsWith('/login')) {
        const redirect = encodeURIComponent(window.location.pathname + window.location.search)
        window.setTimeout(() => {
          window.location.href = `/login?redirect=${redirect}`
        }, 300)
      }
    }

    ElMessage.error(message)
    return Promise.reject(new ApiError(message, status))
  },
)

export async function apiRequest<T>(config: AxiosRequestConfig): Promise<T> {
  const response = await http.request<ApiResponse<T>>(config)
  if (response.data.code !== 0) {
    throw new ApiError(response.data.message || '请求失败', response.status)
  }
  return response.data.data
}

export function errorMessage(error: unknown, fallback = '操作失败，请稍后重试'): string {
  return error instanceof Error ? error.message : fallback
}
