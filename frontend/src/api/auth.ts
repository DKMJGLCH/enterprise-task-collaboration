import { apiRequest } from './http'
import type { LoginResponse, UserProfile } from '@/types'

export function loginApi(payload: { username: string; password: string }) {
  return apiRequest<LoginResponse>({
    url: '/auth/login',
    method: 'POST',
    data: payload,
  })
}

export function meApi() {
  return apiRequest<UserProfile>({ url: '/auth/me' })
}

export function logoutApi() {
  return apiRequest<void>({ url: '/auth/logout', method: 'POST' })
}
