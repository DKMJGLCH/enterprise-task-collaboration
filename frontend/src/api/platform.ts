import { apiRequest } from './http'
import type {
  DashboardData,
  FileItem,
  FileListParams,
  LogListParams,
  OperationLogItem,
  PageResult,
  UserBrief,
  UserCreatePayload,
  UserListParams,
  UserRecord,
  UserUpdatePayload,
  RoleInfo,
} from '@/types'

export function getDashboard(refresh = false) {
  return apiRequest<DashboardData>({ url: '/dashboard', params: { refresh } })
}

export function listFileItems(params: FileListParams) {
  return apiRequest<PageResult<FileItem>>({ url: '/files', params })
}

export function uploadFile(
  file: File,
  taskId?: number | null,
  onProgress?: (percent: number) => void,
) {
  const form = new FormData()
  form.append('file', file)
  if (taskId) form.append('taskId', String(taskId))
  return apiRequest<FileItem>({
    url: '/files',
    method: 'POST',
    data: form,
    onUploadProgress: (event) => {
      if (event.total && onProgress) {
        onProgress(Math.round((event.loaded / event.total) * 100))
      }
    },
  })
}

export function removeFile(id: number) {
  return apiRequest<void>({ url: `/files/${id}`, method: 'DELETE' })
}

export async function downloadFile(item: FileItem) {
  const response = await import('./http').then(({ http }) =>
    http.get<Blob>(`/files/${item.id}/download`, { responseType: 'blob' }),
  )
  const url = URL.createObjectURL(response.data)
  const link = document.createElement('a')
  link.href = url
  link.download = item.originalName
  document.body.appendChild(link)
  link.click()
  link.remove()
  window.setTimeout(() => URL.revokeObjectURL(url), 1000)
}

export function listLogItems(params: LogListParams) {
  return apiRequest<PageResult<OperationLogItem>>({ url: '/logs', params })
}

export function getLogModules() {
  return apiRequest<string[]>({ url: '/logs/modules' })
}

export function getUserOptions() {
  return apiRequest<UserBrief[]>({ url: '/users/options' })
}

export function listUsers(params: UserListParams) {
  return apiRequest<PageResult<UserRecord>>({ url: '/users', params })
}

export function getRoles() {
  return apiRequest<RoleInfo[]>({ url: '/users/roles' })
}

export function createUser(payload: UserCreatePayload) {
  return apiRequest<UserRecord>({ url: '/users', method: 'POST', data: payload })
}

export function updateUser(id: number, payload: UserUpdatePayload) {
  return apiRequest<UserRecord>({ url: `/users/${id}`, method: 'PUT', data: payload })
}

export function resetUserPassword(id: number, newPassword: string) {
  return apiRequest<void>({
    url: `/users/${id}/reset-password`,
    method: 'POST',
    data: { newPassword },
  })
}
