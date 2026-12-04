export interface ApiResponse<T> {
  code: number
  message: string
  data: T
  timestamp: string
}

export interface PageResult<T> {
  items: T[]
  total: number
  page: number
  size: number
  totalPages: number
}

export interface UserBrief {
  id: number
  username: string
  realName: string
  avatar?: string | null
  department?: string | null
  jobTitle?: string | null
}

export interface UserProfile {
  id: number
  username: string
  realName: string
  email?: string | null
  avatar?: string | null
  department?: string | null
  jobTitle?: string | null
  lastLoginAt?: string | null
  roles: string[]
  roleNames: string[]
  permissions: string[]
}

export interface LoginResponse {
  token: string
  tokenType: string
  expiresIn: number
  expiresAt: string
  user: UserProfile
}

export interface RoleInfo {
  id: number
  code: string
  name: string
  description?: string | null
}

export interface UserRecord {
  id: number
  username: string
  realName: string
  email?: string | null
  avatar?: string | null
  department?: string | null
  jobTitle?: string | null
  status: number
  roles: RoleInfo[]
  lastLoginAt?: string | null
  createdAt: string
}

export type TaskStatus = 'TODO' | 'IN_PROGRESS' | 'IN_REVIEW' | 'DONE' | 'CANCELLED'
export type TaskPriority = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT'

export interface TaskItem {
  id: number
  taskNo: string
  title: string
  description?: string | null
  status: TaskStatus
  statusLabel: string
  priority: TaskPriority
  priorityLabel: string
  progress: number
  assignee?: UserBrief | null
  creator: UserBrief
  dueDate?: string | null
  completedAt?: string | null
  overdue: boolean
  version: number
  commentCount: number
  createdAt: string
  updatedAt: string
}

export interface TaskDetailData {
  task: TaskItem
  comments: TaskCommentItem[]
  activities: TaskActivityItem[]
}

export interface TaskCommentItem {
  id: number
  taskId: number
  user: UserBrief
  content: string
  createdAt: string
}

export interface TaskActivityItem {
  id: number
  operator: UserBrief
  action: string
  actionLabel: string
  fromStatus?: TaskStatus | null
  fromStatusLabel?: string | null
  toStatus?: TaskStatus | null
  toStatusLabel?: string | null
  detail?: string | null
  createdAt: string
}

export interface TaskPayload {
  title: string
  description?: string
  priority: TaskPriority
  assigneeId?: number | null
  dueDate?: string | null
  progress: number
}

export interface TaskUpdatePayload extends TaskPayload {
  version: number
}

export interface TaskListParams {
  page?: number
  size?: number
  keyword?: string
  status?: TaskStatus | ''
  priority?: TaskPriority | ''
  assigneeId?: number | null
  creatorId?: number | null
  view?: string
  dueDateFrom?: string
  dueDateTo?: string
  overdue?: boolean
}

export interface DistributionItem {
  code: string
  label: string
  value: number
}

export interface TrendPoint {
  date: string
  label: string
  created: number
  completed: number
}

export interface WorkloadItem {
  userId: number
  name: string
  avatar?: string | null
  total: number
  completed: number
  pending: number
}

export interface DashboardOverview {
  totalTasks: number
  inProgressTasks: number
  completedTasks: number
  overdueTasks: number
  completionRate: number
  teamMembers: number
}

export interface DashboardData {
  overview: DashboardOverview
  trend: TrendPoint[]
  statusDistribution: DistributionItem[]
  priorityDistribution: DistributionItem[]
  workload: WorkloadItem[]
  recentTasks: TaskItem[]
  myTasks: TaskItem[]
  generatedAt: string
}

export interface FileItem {
  id: number
  originalName: string
  contentType?: string | null
  sizeBytes: number
  storageType: string
  taskId?: number | null
  taskNo?: string | null
  uploader: UserBrief
  downloadUrl: string
  createdAt: string
}

export interface FileListParams {
  page?: number
  size?: number
  keyword?: string
  taskId?: number | null
}

export interface OperationLogItem {
  id: number
  userId?: number | null
  username?: string | null
  module: string
  action: string
  requestMethod?: string | null
  requestUri?: string | null
  requestParams?: string | null
  ip?: string | null
  userAgent?: string | null
  httpStatus: number
  success: boolean
  errorMessage?: string | null
  durationMs: number
  createdAt: string
}

export interface LogListParams {
  page?: number
  size?: number
  keyword?: string
  module?: string
  success?: boolean | ''
  startDate?: string
  endDate?: string
}

export interface UserListParams {
  page?: number
  size?: number
  keyword?: string
  status?: number | ''
  roleCode?: string
}

export interface UserCreatePayload {
  username: string
  password: string
  realName: string
  email?: string
  department?: string
  jobTitle?: string
  status: number
  roleCodes: string[]
}

export interface UserUpdatePayload {
  realName: string
  email?: string
  department?: string
  jobTitle?: string
  status: number
  roleCodes: string[]
}

export interface Paged<T> {
  items: T[]
  total: number
  page: number
  size: number
  totalPages: number
}
