import { apiRequest } from './http'
import type {
  PageResult,
  TaskCommentItem,
  TaskDetailData,
  TaskItem,
  TaskListParams,
  TaskPayload,
  TaskStatus,
  TaskUpdatePayload,
} from '@/types'

export function listTasks(params: TaskListParams) {
  return apiRequest<PageResult<TaskItem>>({ url: '/tasks', params })
}

export function getTaskDetail(id: number) {
  return apiRequest<TaskDetailData>({ url: `/tasks/${id}` })
}

export function createTask(payload: TaskPayload) {
  return apiRequest<TaskItem>({ url: '/tasks', method: 'POST', data: payload })
}

export function updateTask(id: number, payload: TaskUpdatePayload) {
  return apiRequest<TaskItem>({ url: `/tasks/${id}`, method: 'PUT', data: payload })
}

export function deleteTask(id: number) {
  return apiRequest<void>({ url: `/tasks/${id}`, method: 'DELETE' })
}

export function transitionTask(
  id: number,
  payload: { status: TaskStatus; comment?: string },
) {
  return apiRequest<TaskItem>({
    url: `/tasks/${id}/transition`,
    method: 'POST',
    data: payload,
  })
}

export function addTaskComment(taskId: number, content: string) {
  return apiRequest<TaskCommentItem>({
    url: `/tasks/${taskId}/comments`,
    method: 'POST',
    data: { content },
  })
}

export function deleteTaskComment(taskId: number, commentId: number) {
  return apiRequest<void>({
    url: `/tasks/${taskId}/comments/${commentId}`,
    method: 'DELETE',
  })
}
