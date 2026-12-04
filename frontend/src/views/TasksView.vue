<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import PriorityTag from '@/components/PriorityTag.vue'
import UserAvatar from '@/components/UserAvatar.vue'
import EmptyState from '@/components/EmptyState.vue'
import TaskFormDialog from '@/components/TaskFormDialog.vue'
import TaskDetailDrawer from '@/components/TaskDetailDrawer.vue'
import { deleteTask, listTasks } from '@/api/tasks'
import { getUserOptions } from '@/api/platform'
import { useAuthStore } from '@/stores/auth'
import {
  PAGE_SIZES,
  TASK_PRIORITY_OPTIONS,
  TASK_STATUS_OPTIONS,
} from '@/utils/constants'
import { dueLabel, fromNow } from '@/utils/date'
import type {
  TaskItem,
  TaskListParams,
  TaskPriority,
  TaskStatus,
  UserBrief,
} from '@/types'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const tasks = ref<TaskItem[]>([])
const users = ref<UserBrief[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const loading = ref(false)
const deletingId = ref<number | null>(null)
const formOpen = ref(false)
const editingTask = ref<TaskItem | null>(null)
const detailOpen = ref(false)
const currentTaskId = ref<number | null>(null)
const detailRef = ref<InstanceType<typeof TaskDetailDrawer> | null>(null)

const viewOptions = [
  { value: 'all', label: '全部任务' },
  { value: 'assigned', label: '我负责的' },
  { value: 'created', label: '我创建的' },
]

const filters = reactive<{
  keyword: string
  status: TaskStatus | ''
  priority: TaskPriority | ''
  assigneeId?: number
  view: string
}>({
  keyword: '',
  status: '',
  priority: '',
  assigneeId: undefined,
  view: 'all',
})

watch(
  () => [route.query.create, route.query.task] as const,
  ([create, taskId]) => {
    if (create === '1' && auth.hasPermission('TASK_CREATE')) {
      openCreate()
      clearTaskQuery()
    }
    if (typeof taskId === 'string') {
      const id = Number(taskId)
      if (Number.isFinite(id) && id > 0) {
        openDetail(id)
        clearTaskQuery()
      }
    }
  },
  { immediate: true },
)

onMounted(async () => {
  await Promise.all([loadTasks(), loadUsers()])
})

async function loadUsers() {
  try {
    users.value = await getUserOptions()
  } catch {
    users.value = []
  }
}

async function loadTasks() {
  loading.value = true
  try {
    const params: TaskListParams = {
      page: page.value,
      size: size.value,
      view: filters.view,
    }
    if (filters.keyword.trim()) params.keyword = filters.keyword.trim()
    if (filters.status) params.status = filters.status
    if (filters.priority) params.priority = filters.priority
    if (filters.assigneeId) params.assigneeId = filters.assigneeId
    const result = await listTasks(params)
    tasks.value = result.items
    total.value = result.total
    if (result.total > 0 && page.value > result.totalPages) {
      page.value = Math.max(1, result.totalPages)
      await loadTasks()
    }
  } finally {
    loading.value = false
  }
}

function applyFilters() {
  page.value = 1
  void loadTasks()
}

function resetFilters() {
  filters.keyword = ''
  filters.status = ''
  filters.priority = ''
  filters.assigneeId = undefined
  page.value = 1
  void loadTasks()
}

function switchView(view: string) {
  if (filters.view === view) return
  filters.view = view
  page.value = 1
  void loadTasks()
}

function handleCurrentChange(value: number) {
  page.value = value
  void loadTasks()
}

function handleSizeChange(value: number) {
  size.value = value
  page.value = 1
  void loadTasks()
}

function openCreate() {
  editingTask.value = null
  formOpen.value = true
}

function openEdit(task: TaskItem) {
  editingTask.value = task
  formOpen.value = true
}

function openDetail(id: number) {
  currentTaskId.value = id
  detailOpen.value = true
}

function handleRowClick(row: TaskItem) {
  openDetail(row.id)
}

function handleDetailClose(value: boolean) {
  detailOpen.value = value
  if (!value) {
    window.setTimeout(() => {
      if (!detailOpen.value) currentTaskId.value = null
    }, 220)
  }
}

function clearTaskQuery() {
  const query = { ...route.query }
  delete query.create
  delete query.task
  if (Object.keys(query).length !== Object.keys(route.query).length) {
    void router.replace({ query })
  }
}

async function handleSaved() {
  await loadTasks()
  await detailRef.value?.reload()
}

async function handleDelete(task: TaskItem) {
  try {
    await ElMessageBox.confirm(
      `确定删除「${task.title}」吗？删除后将从团队看板中移除。`,
      '删除任务',
      {
        type: 'warning',
        confirmButtonText: '删除任务',
        cancelButtonText: '取消',
      },
    )
  } catch {
    return
  }
  deletingId.value = task.id
  try {
    await deleteTask(task.id)
    ElMessage.success('任务已删除')
    if (currentTaskId.value === task.id) {
      detailOpen.value = false
      currentTaskId.value = null
    }
    await loadTasks()
  } finally {
    deletingId.value = null
  }
}

function canEditTask(task: TaskItem): boolean {
  return (
    auth.hasRole('ADMIN') ||
    auth.hasRole('MANAGER') ||
    task.creator.id === auth.user?.id
  )
}

function canDeleteTask(): boolean {
  return auth.hasPermission('TASK_DELETE')
}

function taskInitial(title: string): string {
  return title.trim().slice(0, 1) || 'T'
}
</script>

<template>
  <div class="tf-page tasks-page">
    <PageHeader
      kicker="Collaboration hub"
      title="任务中心"
      description="拆解目标、明确责任、推进状态。每一件重要的事，都值得被清晰追踪。"
    >
      <template #actions>
        <el-button v-if="auth.hasPermission('TASK_CREATE')" type="primary" @click="openCreate">
          <el-icon><Plus /></el-icon>
          创建任务
        </el-button>
      </template>
    </PageHeader>

    <div class="view-tabs">
      <button
        v-for="view in viewOptions"
        :key="view.value"
        class="view-tab"
        :class="{ 'is-active': filters.view === view.value }"
        @click="switchView(view.value)"
      >
        {{ view.label }}
        <span v-if="filters.view === view.value" class="view-count">{{ total }}</span>
      </button>
      <div class="view-tabs__spacer" />
      <span class="view-scope">
        <svg viewBox="0 0 16 16" fill="none"><circle cx="8" cy="8" r="5.5" stroke="currentColor" stroke-width="1.2"/><path d="M8 5v3l2 1.2" stroke="currentColor" stroke-width="1.2" stroke-linecap="round"/></svg>
        {{ auth.hasRole('ADMIN') || auth.hasRole('MANAGER') ? '全团队任务视图' : '仅展示与我相关的任务' }}
      </span>
    </div>

    <div class="filter-bar">
      <el-input
        v-model="filters.keyword"
        class="filter-bar__grow search-input"
        placeholder="搜索任务标题或编号…"
        clearable
        :prefix-icon="Search"
        @keyup.enter="applyFilters"
        @clear="applyFilters"
      />
      <el-select v-model="filters.status" placeholder="全部状态" clearable class="filter-select" @change="applyFilters">
        <el-option v-for="item in TASK_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-select v-model="filters.priority" placeholder="全部优先级" clearable class="filter-select" @change="applyFilters">
        <el-option v-for="item in TASK_PRIORITY_OPTIONS" :key="item.value" :label="`${item.label}优先级`" :value="item.value" />
      </el-select>
      <el-select
        v-model="filters.assigneeId"
        placeholder="全部负责人"
        clearable
        filterable
        class="filter-select filter-select--user"
        @change="applyFilters"
      >
        <el-option v-for="user in users" :key="user.id" :label="user.realName" :value="user.id">
          <div class="user-filter-option">
            <UserAvatar :name="user.realName" :avatar="user.avatar" :seed="user.id" :size="23" />
            <span>{{ user.realName }}</span>
            <small>{{ user.department || user.username }}</small>
          </div>
        </el-option>
      </el-select>
      <el-button type="primary" plain @click="applyFilters">查询</el-button>
      <el-button text @click="resetFilters">重置</el-button>
      <div class="filter-spacer" />
      <span class="toolbar-count">共 <strong>{{ total }}</strong> 个任务</span>
    </div>

    <div class="surface-card table-card" v-loading="loading" element-loading-text="正在加载任务…">
      <el-table
        :data="tasks"
        row-class-name="task-table-row"
        :show-header="true"
        @row-click="handleRowClick"
      >
        <el-table-column label="任务" min-width="300">
          <template #default="{ row }: { row: TaskItem }">
            <div class="task-cell">
              <span class="task-monogram" :class="{ 'is-overdue': row.overdue }">{{ taskInitial(row.title) }}</span>
              <div class="task-cell__copy">
                <strong>{{ row.title }}</strong>
                <div>
                  <span class="task-no">{{ row.taskNo }}</span>
                  <span v-if="row.overdue" class="overdue-mini">逾期</span>
                </div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="104">
          <template #default="{ row }: { row: TaskItem }">
            <StatusTag :status="row.status" :label="row.statusLabel" size="small" />
          </template>
        </el-table-column>
        <el-table-column label="优先级" width="92">
          <template #default="{ row }: { row: TaskItem }">
            <PriorityTag :priority="row.priority" :label="row.priorityLabel" />
          </template>
        </el-table-column>
        <el-table-column label="负责人" width="138">
          <template #default="{ row }: { row: TaskItem }">
            <div v-if="row.assignee" class="assignee-cell">
              <UserAvatar :name="row.assignee.realName" :avatar="row.assignee.avatar" :seed="row.assignee.id" :size="26" />
              <span>{{ row.assignee.realName }}</span>
            </div>
            <span v-else class="assignee-empty">未分配</span>
          </template>
        </el-table-column>
        <el-table-column label="截止时间" width="122">
          <template #default="{ row }: { row: TaskItem }">
            <span class="due-cell" :class="{ 'is-overdue': row.overdue }">
              {{ dueLabel(row.dueDate, row.overdue) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="进度" width="126">
          <template #default="{ row }: { row: TaskItem }">
            <div class="progress-cell">
              <div class="progress-track">
                <span
                  :style="{
                    width: `${row.progress}%`,
                    background: row.status === 'DONE' ? '#10b981' : row.status === 'CANCELLED' ? '#cbd5e1' : '#6366f1',
                  }"
                />
              </div>
              <em>{{ row.progress }}%</em>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="最近更新" width="102">
          <template #default="{ row }: { row: TaskItem }">
            <span class="updated-cell">{{ fromNow(row.updatedAt) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="" width="90" fixed="right" align="right">
          <template #default="{ row }: { row: TaskItem }">
            <div class="row-actions" @click.stop>
              <el-tooltip content="查看详情" placement="top" :show-after="350">
                <button class="row-action" @click="openDetail(row.id)">
                  <svg viewBox="0 0 18 18" fill="none"><path d="M2.5 9s2.3-4.2 6.5-4.2S15.5 9 15.5 9s-2.3 4.2-6.5 4.2S2.5 9 2.5 9z" stroke="currentColor" stroke-width="1.3"/><circle cx="9" cy="9" r="1.8" stroke="currentColor" stroke-width="1.3"/></svg>
                </button>
              </el-tooltip>
              <el-tooltip v-if="canEditTask(row)" content="编辑任务" placement="top" :show-after="350">
                <button class="row-action" @click="openEdit(row)">
                  <svg viewBox="0 0 18 18" fill="none"><path d="M12.4 3.1l2.5 2.5M3 15l.7-3.3 7.4-7.4a1.6 1.6 0 012.3 0l.3.3a1.6 1.6 0 010 2.3L6.3 14.3 3 15z" stroke="currentColor" stroke-width="1.3" stroke-linecap="round" stroke-linejoin="round"/></svg>
                </button>
              </el-tooltip>
              <el-tooltip v-if="canDeleteTask()" content="删除任务" placement="top" :show-after="350">
                <button class="row-action row-action--danger" :disabled="deletingId === row.id" @click="handleDelete(row)">
                  <svg viewBox="0 0 18 18" fill="none"><path d="M4 5.5h10M7 5.5V4h4v1.5M5.5 5.5L6 14h6l.5-8.5" stroke="currentColor" stroke-width="1.3" stroke-linecap="round" stroke-linejoin="round"/></svg>
                </button>
              </el-tooltip>
            </div>
          </template>
        </el-table-column>
        <template #empty>
          <EmptyState
            title="没有找到匹配的任务"
            description="试试调整筛选条件，或创建一个新的任务推动团队前进。"
          >
            <el-button v-if="auth.hasPermission('TASK_CREATE')" type="primary" size="small" @click="openCreate">
              创建任务
            </el-button>
          </EmptyState>
        </template>
      </el-table>

      <div v-if="total > 0" class="table-footer">
        <span class="table-footer__tip">按最近更新时间排序</span>
        <el-pagination
          background
          layout="sizes, prev, pager, next"
          :total="total"
          :current-page="page"
          :page-size="size"
          :page-sizes="PAGE_SIZES"
          @current-change="handleCurrentChange"
          @size-change="handleSizeChange"
        />
      </div>
    </div>

    <div class="mobile-task-list" v-loading="loading">
      <article
        v-for="task in tasks"
        :key="task.id"
        class="mobile-task-card"
        @click="openDetail(task.id)"
      >
        <div class="mobile-task-top">
          <StatusTag :status="task.status" :label="task.statusLabel" size="small" />
          <PriorityTag :priority="task.priority" :label="task.priorityLabel" />
          <span v-if="task.overdue" class="overdue-mini">逾期</span>
          <span class="mobile-task-no">{{ task.taskNo }}</span>
        </div>
        <h3>{{ task.title }}</h3>
        <div class="mobile-task-progress">
          <div><span :style="{ width: `${task.progress}%` }" /></div>
          <em>{{ task.progress }}%</em>
        </div>
        <div class="mobile-task-footer">
          <span v-if="task.assignee" class="assignee-cell">
            <UserAvatar :name="task.assignee.realName" :avatar="task.assignee.avatar" :seed="task.assignee.id" :size="23" />
            {{ task.assignee.realName }}
          </span>
          <span v-else class="assignee-empty">未分配</span>
          <span class="due-cell" :class="{ 'is-overdue': task.overdue }">{{ dueLabel(task.dueDate, task.overdue) }}</span>
        </div>
      </article>
      <EmptyState v-if="!loading && !tasks.length" title="暂无任务" description="创建第一个任务，让团队从清晰的目标开始。" />
      <div v-if="total > 0" class="mobile-pagination">
        <el-pagination
          background
          layout="prev, pager, next"
          :total="total"
          :current-page="page"
          :page-size="size"
          @current-change="handleCurrentChange"
        />
      </div>
    </div>

    <TaskFormDialog
      v-model="formOpen"
      :task="editingTask"
      :users="users"
      @saved="handleSaved"
    />

    <TaskDetailDrawer
      ref="detailRef"
      v-model="detailOpen"
      :task-id="currentTaskId"
      @changed="loadTasks"
      @edit="openEdit"
    />
  </div>
</template>

<style scoped>
.view-tabs {
  display: flex;
  align-items: center;
  gap: 4px;
  min-height: 40px;
  padding-bottom: 2px;
  border-bottom: 1px solid #e5eaf2;
}

.view-tab {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 40px;
  padding: 0 12px;
  border: none;
  color: #8491a5;
  background: transparent;
  font-size: 12px;
  font-weight: 580;
  cursor: pointer;
}

.view-tab::after {
  position: absolute;
  right: 12px;
  bottom: -3px;
  left: 12px;
  height: 2px;
  border-radius: 2px;
  background: transparent;
  content: "";
}

.view-tab:hover {
  color: #475569;
}

.view-tab.is-active {
  color: var(--tf-primary);
  font-weight: 680;
}

.view-tab.is-active::after {
  background: var(--tf-primary);
}

.view-count {
  display: inline-grid;
  min-width: 18px;
  height: 17px;
  padding: 0 5px;
  border-radius: 999px;
  color: #4f46e5;
  background: #eef2ff;
  font-size: 9px;
  font-weight: 700;
  place-items: center;
}

.view-tabs__spacer {
  flex: 1;
}

.view-scope {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: #a0acbd;
  font-size: 9.5px;
}

.view-scope svg {
  width: 12px;
  height: 12px;
}

.search-input {
  max-width: 270px;
}

.filter-select {
  width: 124px;
}

.filter-select--user {
  width: 142px;
}

.user-filter-option {
  display: flex;
  align-items: center;
  gap: 8px;
}

.user-filter-option small {
  margin-left: auto;
  color: #a5b0c0;
  font-size: 10px;
}

.table-card {
  overflow: hidden;
}

.table-card :deep(.el-table) {
  --el-table-row-hover-bg-color: #fafbff;
}

.table-card :deep(.task-table-row) {
  cursor: pointer;
}

.task-cell {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.task-monogram {
  display: grid;
  flex: 0 0 auto;
  width: 33px;
  height: 33px;
  border: 1px solid #eef2ff;
  border-radius: 9px;
  color: #6366f1;
  background: linear-gradient(145deg, #f5f7ff, #eef2ff);
  font-size: 11px;
  font-weight: 700;
  place-items: center;
}

.task-monogram.is-overdue {
  border-color: #fee2e2;
  color: #e11d48;
  background: linear-gradient(145deg, #fff7f8, #fef2f2);
}

.task-cell__copy {
  min-width: 0;
}

.task-cell__copy strong {
  display: block;
  overflow: hidden;
  color: #263449;
  font-size: 12px;
  font-weight: 590;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.task-cell__copy > div {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 2px;
}

.task-no {
  color: #a3afc1;
  font-family: "SFMono-Regular", Consolas, monospace;
  font-size: 8px;
  letter-spacing: -0.02em;
}

.overdue-mini {
  padding: 1px 5px;
  border-radius: 4px;
  color: #dc2626;
  background: #fef2f2;
  font-size: 7.5px;
  font-weight: 600;
}

.assignee-cell {
  display: flex;
  align-items: center;
  gap: 6px;
  color: #536278;
  font-size: 10.5px;
  white-space: nowrap;
}

.assignee-empty {
  color: #aab4c3;
  font-size: 10px;
}

.due-cell {
  color: #6d7d93;
  font-size: 10.5px;
  white-space: nowrap;
}

.due-cell.is-overdue {
  color: #dc2626;
  font-weight: 600;
}

.progress-cell {
  display: flex;
  align-items: center;
  gap: 7px;
}

.progress-track {
  flex: 1;
  height: 4px;
  overflow: hidden;
  border-radius: 99px;
  background: #f1f5f9;
}

.progress-track span {
  display: block;
  height: 100%;
  border-radius: inherit;
  transition: width 0.3s ease;
}

.progress-cell em {
  width: 27px;
  color: #7b8aa1;
  font-size: 9px;
  font-style: normal;
  text-align: right;
}

.updated-cell {
  color: #9aa6b8;
  font-size: 9.5px;
  white-space: nowrap;
}

.row-actions {
  display: flex;
  justify-content: flex-end;
  gap: 1px;
}

.row-action {
  display: grid;
  width: 27px;
  height: 27px;
  padding: 0;
  border: none;
  border-radius: 7px;
  color: #94a3b8;
  background: transparent;
  cursor: pointer;
  place-items: center;
}

.row-action:hover {
  color: var(--tf-primary);
  background: #eef2ff;
}

.row-action--danger:hover {
  color: #dc2626;
  background: #fef2f2;
}

.row-action:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}

.row-action svg {
  width: 15px;
  height: 15px;
}

.table-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 14px 2px 20px;
  border-top: 1px solid #f1f4f9;
}

.table-footer__tip {
  color: #b0bac8;
  font-size: 9px;
}

.table-footer :deep(.el-pagination) {
  padding: 13px 6px;
}

.mobile-task-list {
  display: none;
}

@media (max-width: 900px) {
  .view-scope {
    display: none;
  }

  .search-input {
    max-width: none;
  }

  .filter-select,
  .filter-select--user {
    flex: 1 1 120px;
    width: auto;
  }

  .toolbar-count {
    display: none;
  }

  .table-footer {
    flex-direction: column;
    align-items: flex-end;
    padding: 8px 10px;
  }

  .table-footer__tip {
    display: none;
  }
}

@media (max-width: 760px) {
  .table-card {
    display: none;
  }

  .mobile-task-list {
    display: flex;
    min-height: 100px;
    flex-direction: column;
    gap: 9px;
  }

  .mobile-task-card {
    padding: 14px;
    border: 1px solid var(--tf-border);
    border-radius: 14px;
    background: #fff;
    box-shadow: var(--tf-shadow-sm);
    cursor: pointer;
  }

  .mobile-task-card:active {
    background: #fbfcff;
  }

  .mobile-task-top {
    display: flex;
    align-items: center;
    gap: 6px;
  }

  .mobile-task-no {
    margin-left: auto;
    color: #aab4c3;
    font-family: "SFMono-Regular", Consolas, monospace;
    font-size: 7.5px;
  }

  .mobile-task-card h3 {
    margin: 10px 0 11px;
    color: #263449;
    font-size: 13px;
    font-weight: 620;
    line-height: 1.5;
  }

  .mobile-task-progress {
    display: flex;
    align-items: center;
    gap: 9px;
  }

  .mobile-task-progress > div {
    flex: 1;
    height: 4px;
    overflow: hidden;
    border-radius: 99px;
    background: #f1f5f9;
  }

  .mobile-task-progress span {
    display: block;
    height: 100%;
    border-radius: inherit;
    background: #6366f1;
  }

  .mobile-task-progress em {
    color: #8491a5;
    font-size: 9px;
    font-style: normal;
  }

  .mobile-task-footer {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding-top: 10px;
    margin-top: 10px;
    border-top: 1px dashed #f0f3f8;
  }

  .mobile-pagination {
    display: flex;
    justify-content: center;
    padding: 4px 0 8px;
  }

  .mobile-pagination :deep(.el-pagination) {
    padding: 6px 0;
  }

  .view-tabs {
    overflow-x: auto;
  }

  .view-tab {
    flex: 0 0 auto;
  }
}
</style>
