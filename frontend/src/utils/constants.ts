import type { TaskPriority, TaskStatus } from '@/types'

export const TASK_STATUS_META: Record<
  TaskStatus,
  { label: string; color: string; bg: string; border: string }
> = {
  TODO: { label: '待处理', color: '#64748b', bg: '#f1f5f9', border: '#e2e8f0' },
  IN_PROGRESS: { label: '进行中', color: '#4f46e5', bg: '#eef2ff', border: '#e0e7ff' },
  IN_REVIEW: { label: '待验收', color: '#b45309', bg: '#fffbeb', border: '#fef3c7' },
  DONE: { label: '已完成', color: '#047857', bg: '#ecfdf5', border: '#d1fae5' },
  CANCELLED: { label: '已取消', color: '#94a3b8', bg: '#f8fafc', border: '#e2e8f0' },
}

export const TASK_STATUS_OPTIONS = (Object.keys(TASK_STATUS_META) as TaskStatus[]).map((value) => ({
  value,
  label: TASK_STATUS_META[value].label,
}))

export const STATUS_FLOW: Record<TaskStatus, TaskStatus[]> = {
  TODO: ['IN_PROGRESS', 'CANCELLED'],
  IN_PROGRESS: ['TODO', 'IN_REVIEW', 'CANCELLED'],
  IN_REVIEW: ['IN_PROGRESS', 'DONE', 'CANCELLED'],
  DONE: ['IN_PROGRESS'],
  CANCELLED: ['TODO'],
}

export const MAIN_FLOW: TaskStatus[] = ['TODO', 'IN_PROGRESS', 'IN_REVIEW', 'DONE']

export const TASK_PRIORITY_META: Record<
  TaskPriority,
  { label: string; color: string; bg: string; rank: number }
> = {
  LOW: { label: '低', color: '#64748b', bg: '#f1f5f9', rank: 1 },
  MEDIUM: { label: '中', color: '#2563eb', bg: '#eff6ff', rank: 2 },
  HIGH: { label: '高', color: '#c2410c', bg: '#fff7ed', rank: 3 },
  URGENT: { label: '紧急', color: '#dc2626', bg: '#fef2f2', rank: 4 },
}

export const TASK_PRIORITY_OPTIONS = (
  Object.keys(TASK_PRIORITY_META) as TaskPriority[]
).map((value) => ({ value, label: TASK_PRIORITY_META[value].label }))

export const ROLE_META: Record<string, { color: string; bg: string; summary: string }> = {
  ADMIN: { color: '#4338ca', bg: '#eef2ff', summary: '平台配置、成员与审计管理' },
  MANAGER: { color: '#0f766e', bg: '#f0fdfa', summary: '全量任务、分配与数据看板' },
  MEMBER: { color: '#475569', bg: '#f8fafc', summary: '参与任务执行与协作讨论' },
}

export const ALLOWED_FILE_EXTENSIONS =
  'jpg,jpeg,png,gif,webp,pdf,doc,docx,xls,xlsx,ppt,pptx,txt,md,csv,zip,rar'

export const PAGE_SIZES = [10, 20, 50]
