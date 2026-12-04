<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import {
  ElMessage,
  ElMessageBox,
  type UploadRawFile,
  type UploadRequestOptions,
} from 'element-plus'
import type { TaskDetailData, TaskItem, TaskStatus } from '@/types'
import {
  addTaskComment,
  deleteTaskComment,
  getTaskDetail,
  transitionTask,
} from '@/api/tasks'
import {
  downloadFile as downloadFileItem,
  listFileItems,
  removeFile,
  uploadFile as uploadFileItem,
} from '@/api/platform'
import UserAvatar from '@/components/UserAvatar.vue'
import StatusTag from '@/components/StatusTag.vue'
import PriorityTag from '@/components/PriorityTag.vue'
import EmptyState from '@/components/EmptyState.vue'
import { useAuthStore } from '@/stores/auth'
import {
  ALLOWED_FILE_EXTENSIONS,
  MAIN_FLOW,
  STATUS_FLOW,
  TASK_STATUS_META,
} from '@/utils/constants'
import { dueLabel, formatDate, formatDateTime, fromNow } from '@/utils/date'
import { fileExtension, formatFileSize } from '@/utils/format'
import type { FileItem } from '@/types'

const props = defineProps<{
  modelValue: boolean
  taskId: number | null
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  changed: []
  edit: [task: TaskItem]
}>()

const auth = useAuthStore()
const detail = ref<TaskDetailData | null>(null)
const files = ref<FileItem[]>([])
const loading = ref(false)
const loadError = ref(false)
const activeTab = ref<'overview' | 'comments' | 'activity' | 'files'>('overview')
const commentText = ref('')
const commentSubmitting = ref(false)
const transitionTarget = ref<TaskStatus | null>(null)
const transitionNote = ref('')
const transitionSubmitting = ref(false)
const showTransitionDialog = ref(false)
const uploading = ref(false)
const uploadProgress = ref(0)
const downloadingId = ref<number | null>(null)

const task = computed(() => detail.value?.task || null)
const comments = computed(() => detail.value?.comments || [])
const activities = computed(() => detail.value?.activities || [])
const canEdit = computed(() => {
  if (!task.value || !auth.user) return false
  return auth.hasRole('ADMIN') || auth.hasRole('MANAGER') || task.value.creator.id === auth.user.id
})
const canDeleteComment = computed(
  () => auth.hasRole('ADMIN') || auth.hasRole('MANAGER'),
)
const canTransition = computed(
  () => Boolean(task.value) && auth.hasPermission('TASK_TRANSITION'),
)
const allowedTransitions = computed<TaskStatus[]>(() => {
  if (!task.value || !canTransition.value) return []
  return STATUS_FLOW[task.value.status] || []
})
const mainStepIndex = computed(() => {
  if (!task.value) return -1
  const index = MAIN_FLOW.indexOf(task.value.status)
  return task.value.status === 'DONE' ? MAIN_FLOW.length - 1 : index
})

function transitionLabel(target: TaskStatus): string {
  if (target === 'TODO') return '恢复待处理'
  if (target === 'IN_PROGRESS') {
    if (task.value?.status === 'DONE') return '重新打开'
    if (task.value?.status === 'IN_REVIEW') return '退回修改'
    return '开始处理'
  }
  if (target === 'IN_REVIEW') return '提交验收'
  if (target === 'DONE') return '确认完成'
  return '取消任务'
}

const transitionDescription: Record<TaskStatus, string> = {
  TODO: '将任务恢复为待处理状态，可重新规划。',
  IN_PROGRESS: '开始执行或重新回到进行中状态。',
  IN_REVIEW: '提交当前成果，等待负责人或管理者验收。',
  DONE: '确认交付完成，进度将自动更新为 100%。',
  CANCELLED: '终止该任务，后续可在动态中追溯原因。',
}

watch(
  () => [props.modelValue, props.taskId] as const,
  ([open, id]) => {
    if (open && id) {
      activeTab.value = 'overview'
      void loadAll(id)
    }
  },
  { immediate: true },
)

async function loadAll(id: number) {
  loading.value = true
  loadError.value = false
  detail.value = null
  try {
    const [taskDetail, filePage] = await Promise.all([
      getTaskDetail(id),
      listFileItems({ taskId: id, page: 1, size: 50 }),
    ])
    detail.value = taskDetail
    files.value = filePage.items
  } catch {
    loadError.value = true
  } finally {
    loading.value = false
  }
}

async function reloadDetail() {
  if (!props.taskId) return
  detail.value = await getTaskDetail(props.taskId)
}

async function reloadFiles() {
  if (!props.taskId) return
  const page = await listFileItems({ taskId: props.taskId, page: 1, size: 50 })
  files.value = page.items
}

async function submitComment() {
  const content = commentText.value.trim()
  if (!content || !props.taskId) return
  commentSubmitting.value = true
  try {
    await addTaskComment(props.taskId, content)
    commentText.value = ''
    await reloadDetail()
    ElMessage.success('评论已发布')
    emit('changed')
  } finally {
    commentSubmitting.value = false
  }
}

async function handleDeleteComment(commentId: number) {
  if (!props.taskId) return
  try {
    await ElMessageBox.confirm('删除后无法恢复，确定删除这条评论吗？', '删除评论', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '保留',
    })
  } catch {
    return
  }
  await deleteTaskComment(props.taskId, commentId)
  await reloadDetail()
  ElMessage.success('评论已删除')
  emit('changed')
}

function openTransition(target: TaskStatus) {
  transitionTarget.value = target
  transitionNote.value = ''
  showTransitionDialog.value = true
}

async function confirmTransition() {
  if (!props.taskId || !transitionTarget.value) return
  transitionSubmitting.value = true
  try {
    await transitionTask(props.taskId, {
      status: transitionTarget.value,
      comment: transitionNote.value.trim() || undefined,
    })
    showTransitionDialog.value = false
    await reloadDetail()
    ElMessage.success(`任务已${transitionTarget.value === 'DONE' ? '完成' : '更新'}`)
    emit('changed')
  } finally {
    transitionSubmitting.value = false
  }
}

function beforeUpload(rawFile: UploadRawFile) {
  const ext = rawFile.name.slice(rawFile.name.lastIndexOf('.') + 1).toLowerCase()
  if (!ALLOWED_FILE_EXTENSIONS.split(',').includes(ext)) {
    ElMessage.warning(`不支持该文件类型，允许：${ALLOWED_FILE_EXTENSIONS}`)
    return false
  }
  if (rawFile.size > 20 * 1024 * 1024) {
    ElMessage.warning('单个文件不能超过 20MB')
    return false
  }
  return true
}

async function handleUpload(options: UploadRequestOptions) {
  if (!props.taskId) return
  uploading.value = true
  uploadProgress.value = 0
  try {
    await uploadFileItem(options.file as File, props.taskId, (value) => {
      uploadProgress.value = value
    })
    ElMessage.success('附件上传成功')
    await Promise.all([reloadFiles(), reloadDetail()])
    emit('changed')
  } finally {
    uploading.value = false
    uploadProgress.value = 0
  }
}

async function handleDownload(file: FileItem) {
  downloadingId.value = file.id
  try {
    await downloadFileItem(file)
  } finally {
    downloadingId.value = null
  }
}

async function handleDeleteFile(file: FileItem) {
  try {
    await ElMessageBox.confirm(`确定删除「${file.originalName}」吗？`, '删除附件', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  await removeFile(file.id)
  await Promise.all([reloadFiles(), reloadDetail()])
  ElMessage.success('附件已删除')
  emit('changed')
}

function canDeleteFile(file: FileItem) {
  return auth.hasRole('ADMIN') || auth.hasRole('MANAGER') || file.uploader.id === auth.user?.id
}

function fileKind(name: string): string {
  const ext = fileExtension(name)
  if (['png', 'jpg', 'jpeg', 'gif', 'webp'].includes(ext)) return 'image'
  if (['xls', 'xlsx', 'csv'].includes(ext)) return 'sheet'
  if (['doc', 'docx', 'txt', 'md', 'pdf'].includes(ext)) return 'doc'
  if (['zip', 'rar'].includes(ext)) return 'archive'
  return 'file'
}

function activityTone(action: string): string {
  if (action === 'STATUS_CHANGED') return 'indigo'
  if (action === 'COMMENTED') return 'cyan'
  if (action === 'FILE_UPLOADED') return 'amber'
  if (action === 'DELETED') return 'red'
  return 'slate'
}

function handleDrawerClose(value: boolean) {
  emit('update:modelValue', value)
}

defineExpose({
  reload: async () => {
    if (!props.taskId) return
    await Promise.all([reloadDetail(), reloadFiles()])
  },
})
</script>

<template>
  <el-drawer
    :model-value="modelValue"
    :with-header="false"
    size="660px"
    class="task-detail-drawer"
    @update:model-value="handleDrawerClose"
  >
    <div class="drawer-shell">
      <template v-if="loading">
        <div class="drawer-hero drawer-hero--loading">
          <div class="skeleton-line skeleton-line--sm" />
          <div class="skeleton-line skeleton-line--lg" />
          <div class="skeleton-line skeleton-line--md" />
        </div>
        <div class="drawer-loading">
          <el-skeleton :rows="8" animated />
        </div>
      </template>

      <template v-else-if="loadError || !task">
        <div class="drawer-hero drawer-hero--error">
          <div class="hero-no">TASKFLOW</div>
          <h2>任务加载失败</h2>
          <p>任务可能已被删除，或你没有访问权限。</p>
        </div>
        <div class="drawer-error-actions">
          <el-button @click="emit('update:modelValue', false)">关闭</el-button>
          <el-button type="primary" @click="props.taskId && loadAll(props.taskId)">重新加载</el-button>
        </div>
      </template>

      <template v-else>
        <section class="drawer-hero">
          <div class="hero-grid" aria-hidden="true" />
          <div class="hero-top">
            <span class="hero-no">{{ task.taskNo }}</span>
            <button class="hero-close" aria-label="关闭详情" @click="emit('update:modelValue', false)">
              <svg viewBox="0 0 20 20" fill="none">
                <path d="M5 5l10 10M15 5L5 15" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" />
              </svg>
            </button>
          </div>

          <div class="hero-title-row">
            <h2>{{ task.title }}</h2>
            <button v-if="canEdit" class="hero-edit" @click="emit('edit', task)">
              <svg viewBox="0 0 20 20" fill="none">
                <path d="M13.8 3.7l2.5 2.5M4 16l.8-3.8 8.5-8.5a1.8 1.8 0 012.5 0l.5.5a1.8 1.8 0 010 2.5l-8.5 8.5L4 16z" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" stroke-linejoin="round" />
              </svg>
              编辑
            </button>
          </div>

          <div class="hero-badges">
            <StatusTag :status="task.status" :label="task.statusLabel" />
            <PriorityTag :priority="task.priority" :label="`${task.priorityLabel}优先级`" />
            <span v-if="task.overdue" class="overdue-badge">已逾期</span>
          </div>

          <div class="hero-progress">
            <div class="hero-progress__meta">
              <span>整体进度</span>
              <strong>{{ task.progress }}%</strong>
            </div>
            <div class="hero-progress__track">
              <span :style="{ width: `${task.progress}%` }" />
            </div>
          </div>
        </section>

        <div class="drawer-tabs">
          <button
            class="drawer-tab"
            :class="{ 'is-active': activeTab === 'overview' }"
            @click="activeTab = 'overview'"
          >
            概览
          </button>
          <button
            class="drawer-tab"
            :class="{ 'is-active': activeTab === 'comments' }"
            @click="activeTab = 'comments'"
          >
            讨论
            <span class="tab-count">{{ comments.length }}</span>
          </button>
          <button
            class="drawer-tab"
            :class="{ 'is-active': activeTab === 'activity' }"
            @click="activeTab = 'activity'"
          >
            动态
            <span class="tab-count">{{ activities.length }}</span>
          </button>
          <button
            class="drawer-tab"
            :class="{ 'is-active': activeTab === 'files' }"
            @click="activeTab = 'files'"
          >
            附件
            <span class="tab-count">{{ files.length }}</span>
          </button>
        </div>

        <div class="drawer-scroll">
          <template v-if="activeTab === 'overview'">
            <section class="meta-grid">
              <div class="meta-item">
                <span class="meta-icon">
                  <svg viewBox="0 0 20 20" fill="none"><circle cx="10" cy="6.5" r="3" stroke="currentColor" stroke-width="1.4"/><path d="M4.5 16c.5-3 2.6-4.7 5.5-4.7s5 1.7 5.5 4.7" stroke="currentColor" stroke-width="1.4" stroke-linecap="round"/></svg>
                </span>
                <div>
                  <small>负责人</small>
                  <div v-if="task.assignee" class="meta-user">
                    <UserAvatar :name="task.assignee.realName" :avatar="task.assignee.avatar" :seed="task.assignee.id" :size="24" />
                    <span>{{ task.assignee.realName }}</span>
                  </div>
                  <strong v-else class="meta-muted">未分配</strong>
                </div>
              </div>
              <div class="meta-item">
                <span class="meta-icon meta-icon--cyan">
                  <svg viewBox="0 0 20 20" fill="none"><path d="M10 2.8l6 3v4c0 3.6-2.3 6.2-6 7.4-3.7-1.2-6-3.8-6-7.4v-4l6-3z" stroke="currentColor" stroke-width="1.4" stroke-linejoin="round"/></svg>
                </span>
                <div>
                  <small>创建人</small>
                  <div class="meta-user">
                    <UserAvatar :name="task.creator.realName" :avatar="task.creator.avatar" :seed="task.creator.id" :size="24" />
                    <span>{{ task.creator.realName }}</span>
                  </div>
                </div>
              </div>
              <div class="meta-item">
                <span class="meta-icon" :class="{ 'meta-icon--red': task.overdue }">
                  <svg viewBox="0 0 20 20" fill="none"><rect x="3.5" y="4.5" width="13" height="12" rx="2" stroke="currentColor" stroke-width="1.4"/><path d="M3.5 8h13M7 2.8v3.4M13 2.8v3.4" stroke="currentColor" stroke-width="1.4" stroke-linecap="round"/></svg>
                </span>
                <div>
                  <small>截止时间</small>
                  <strong :class="{ 'is-danger': task.overdue }">{{ dueLabel(task.dueDate, task.overdue) }}</strong>
                  <em v-if="task.dueDate">{{ formatDate(task.dueDate, 'YYYY年MM月DD日 HH:mm') }}</em>
                </div>
              </div>
              <div class="meta-item">
                <span class="meta-icon meta-icon--amber">
                  <svg viewBox="0 0 20 20" fill="none"><path d="M4 16V8.5M10 16V4M16 16v-5" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>
                </span>
                <div>
                  <small>优先级</small>
                  <strong>{{ task.priorityLabel }}优先级</strong>
                  <em>{{ task.commentCount }} 条讨论</em>
                </div>
              </div>
            </section>

            <section class="detail-section">
              <div class="section-label">任务说明</div>
              <div v-if="task.description" class="description-box">
                <p>{{ task.description }}</p>
              </div>
              <div v-else class="description-box description-box--empty">暂无任务说明，点击右上角编辑补充目标与交付标准。</div>
            </section>

            <section class="detail-section">
              <div class="status-flow-head">
                <div>
                  <div class="section-label">任务路径</div>
                  <p class="section-note">推进前请确认当前阶段交付物已准备就绪。</p>
                </div>
                <span v-if="task.status === 'CANCELLED'" class="flow-cancelled">该任务已取消</span>
              </div>

              <div v-if="task.status !== 'CANCELLED'" class="flow-track">
                <div
                  v-for="(step, index) in MAIN_FLOW"
                  :key="step"
                  class="flow-step"
                  :class="{
                    'is-done': index < mainStepIndex,
                    'is-active': index === mainStepIndex,
                  }"
                >
                  <span class="flow-node">
                    <svg v-if="index < mainStepIndex" viewBox="0 0 12 12" fill="none"><path d="M2.5 6.2l2.2 2.2L9.5 3.7" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/></svg>
                    <template v-else>{{ index + 1 }}</template>
                  </span>
                  <span class="flow-label">{{ TASK_STATUS_META[step].label }}</span>
                  <span v-if="index < MAIN_FLOW.length - 1" class="flow-line" />
                </div>
              </div>

              <div v-if="allowedTransitions.length" class="transition-actions">
                <el-button
                  v-for="target in allowedTransitions"
                  :key="target"
                  :type="target === 'DONE' ? 'primary' : 'default'"
                  :class="{
                    'transition-danger': target === 'CANCELLED',
                    'transition-ghost': target === 'TODO',
                  }"
                  size="default"
                  @click="openTransition(target)"
                >
                  {{ transitionLabel(target) }}
                </el-button>
              </div>
              <p v-else class="transition-hint">当前状态暂无可执行的流转操作或你无相应权限。</p>
            </section>

            <section class="detail-section detail-section--last">
              <div class="section-label">协作信息</div>
              <div class="mini-meta">
                <span>创建于 {{ formatDateTime(task.createdAt) }}</span>
                <i />
                <span>更新于 {{ fromNow(task.updatedAt) }}</span>
                <i />
                <span>{{ files.length }} 个附件</span>
              </div>
            </section>
          </template>

          <template v-else-if="activeTab === 'comments'">
            <section class="comment-composer">
              <UserAvatar :name="auth.user?.realName" :avatar="auth.user?.avatar" :seed="auth.user?.id" :size="34" />
              <div class="composer-main">
                <el-input
                  v-model="commentText"
                  type="textarea"
                  :rows="3"
                  maxlength="2000"
                  show-word-limit
                  resize="none"
                  placeholder="分享进展、提出问题，或 @ 同事一起讨论…"
                  :disabled="!auth.hasPermission('COMMENT_CREATE')"
                  @keydown.ctrl.enter.prevent="submitComment"
                />
                <div class="composer-footer">
                  <span>Ctrl + Enter 快速发送</span>
                  <el-button
                    type="primary"
                    size="small"
                    :loading="commentSubmitting"
                    :disabled="!commentText.trim() || !auth.hasPermission('COMMENT_CREATE')"
                    @click="submitComment"
                  >
                    发布评论
                  </el-button>
                </div>
              </div>
            </section>

            <section v-if="comments.length" class="comment-list">
              <article v-for="comment in comments" :key="comment.id" class="comment-item">
                <UserAvatar :name="comment.user.realName" :avatar="comment.user.avatar" :seed="comment.user.id" :size="34" />
                <div class="comment-body">
                  <div class="comment-head">
                    <strong>{{ comment.user.realName }}</strong>
                    <span>{{ comment.user.department || comment.user.username }}</span>
                    <time>{{ fromNow(comment.createdAt) }}</time>
                    <button
                      v-if="comment.user.id === auth.user?.id || canDeleteComment"
                      class="comment-delete"
                      title="删除评论"
                      @click="handleDeleteComment(comment.id)"
                    >
                      <svg viewBox="0 0 16 16" fill="none"><path d="M3.5 5h9M6.5 5V3.5h3V5M5 5l.5 8h5l.5-8" stroke="currentColor" stroke-width="1.2" stroke-linecap="round" stroke-linejoin="round"/></svg>
                    </button>
                  </div>
                  <p>{{ comment.content }}</p>
                </div>
              </article>
            </section>
            <EmptyState
              v-else
              compact
              title="还没有讨论"
              description="成为第一个留言的人，让任务上下文在协作中保持透明。"
            />
          </template>

          <template v-else-if="activeTab === 'activity'">
            <section v-if="activities.length" class="activity-timeline">
              <article v-for="activity in activities" :key="activity.id" class="activity-item">
                <span class="activity-node" :class="`activity-node--${activityTone(activity.action)}`">
                  <svg v-if="activity.action === 'CREATED'" viewBox="0 0 16 16" fill="none"><path d="M8 3v10M3 8h10" stroke="currentColor" stroke-width="1.5" stroke-linecap="round"/></svg>
                  <svg v-else-if="activity.action === 'STATUS_CHANGED'" viewBox="0 0 16 16" fill="none"><path d="M3.5 5.5h8l-2-2M12.5 10.5h-8l2 2" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" stroke-linejoin="round"/></svg>
                  <svg v-else-if="activity.action === 'COMMENTED'" viewBox="0 0 16 16" fill="none"><path d="M3 4.5h10v6H7.5L5 13v-2.5H3v-6z" stroke="currentColor" stroke-width="1.3" stroke-linejoin="round"/></svg>
                  <svg v-else-if="activity.action === 'FILE_UPLOADED'" viewBox="0 0 16 16" fill="none"><path d="M8 10V3.5M5.5 6L8 3.5 10.5 6M3 10v2.5h10V10" stroke="currentColor" stroke-width="1.3" stroke-linecap="round" stroke-linejoin="round"/></svg>
                  <svg v-else viewBox="0 0 16 16" fill="none"><path d="M10.8 3.2l2 2M3.2 12.8l.6-3 6.4-6.4a1.4 1.4 0 012 0l.4.4a1.4 1.4 0 010 2L6.2 12.2l-3 .6z" stroke="currentColor" stroke-width="1.3" stroke-linecap="round" stroke-linejoin="round"/></svg>
                </span>
                <div class="activity-content">
                  <div class="activity-head">
                    <UserAvatar :name="activity.operator.realName" :avatar="activity.operator.avatar" :seed="activity.operator.id" :size="24" />
                    <strong>{{ activity.operator.realName }}</strong>
                    <span>{{ activity.actionLabel }}</span>
                    <time>{{ fromNow(activity.createdAt) }}</time>
                  </div>
                  <p v-if="activity.action === 'STATUS_CHANGED'" class="activity-detail">
                    <span>{{ activity.fromStatusLabel || '—' }}</span>
                    <svg viewBox="0 0 16 16" fill="none"><path d="M3 8h9M9 5l3 3-3 3" stroke="currentColor" stroke-width="1.2" stroke-linecap="round" stroke-linejoin="round"/></svg>
                    <span>{{ activity.toStatusLabel || '—' }}</span>
                  </p>
                  <p v-if="activity.detail" class="activity-note">{{ activity.detail }}</p>
                  <time class="activity-date">{{ formatDateTime(activity.createdAt) }}</time>
                </div>
              </article>
            </section>
            <EmptyState v-else compact title="暂无动态" description="任务的状态变化、讨论与文件上传会自动汇总到时间线。" />
          </template>

          <template v-else>
            <section class="files-head">
              <div>
                <div class="section-label">任务附件</div>
                <p class="section-note">交付物、参考文件与评审材料集中存放，单个不超过 20MB。</p>
              </div>
              <el-upload
                v-if="auth.hasPermission('FILE_UPLOAD')"
                :show-file-list="false"
                :http-request="handleUpload"
                :before-upload="beforeUpload"
                :accept="ALLOWED_FILE_EXTENSIONS.split(',').map((item) => `.${item}`).join(',')"
              >
                <el-button type="primary" :loading="uploading">
                  {{ uploading ? `上传中 ${uploadProgress}%` : '上传附件' }}
                </el-button>
              </el-upload>
            </section>

            <div v-if="uploading" class="upload-progress">
              <span :style="{ width: `${uploadProgress}%` }" />
            </div>

            <section v-if="files.length" class="file-list">
              <article v-for="file in files" :key="file.id" class="file-item">
                <span class="file-icon" :class="`file-icon--${fileKind(file.originalName)}`">
                  {{ fileExtension(file.originalName).slice(0, 4).toUpperCase() }}
                </span>
                <div class="file-info">
                  <strong :title="file.originalName">{{ file.originalName }}</strong>
                  <div>
                    <span>{{ formatFileSize(file.sizeBytes) }}</span>
                    <i />
                    <span>{{ file.uploader.realName }}</span>
                    <i />
                    <span>{{ fromNow(file.createdAt) }}</span>
                  </div>
                </div>
                <div class="file-actions">
                  <button title="下载" :disabled="downloadingId === file.id" @click="handleDownload(file)">
                    <svg viewBox="0 0 18 18" fill="none"><path d="M9 3v8M5.8 8.2L9 11.4l3.2-3.2M3.5 14.5h11" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" stroke-linejoin="round"/></svg>
                  </button>
                  <button v-if="canDeleteFile(file)" class="is-danger" title="删除" @click="handleDeleteFile(file)">
                    <svg viewBox="0 0 18 18" fill="none"><path d="M4 5.5h10M7 5.5V4h4v1.5M5.5 5.5L6 14h6l.5-8.5" stroke="currentColor" stroke-width="1.3" stroke-linecap="round" stroke-linejoin="round"/></svg>
                  </button>
                </div>
              </article>
            </section>
            <EmptyState v-else compact title="还没有附件" description="上传方案、图片或交付文档，团队成员可以直接下载查看。" />
          </template>
        </div>
      </template>
    </div>

    <el-dialog
      v-model="showTransitionDialog"
      width="430px"
      :title="transitionTarget ? transitionLabel(transitionTarget) : '流转任务'"
      append-to-body
      align-center
    >
      <div v-if="transitionTarget" class="transition-dialog">
        <div class="transition-route">
          <StatusTag v-if="task" :status="task.status" size="small" />
          <svg viewBox="0 0 20 20" fill="none"><path d="M4 10h11M11 6l4 4-4 4" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"/></svg>
          <StatusTag :status="transitionTarget" size="small" />
        </div>
        <p>{{ transitionDescription[transitionTarget] }}</p>
        <label>进展说明 <span>选填</span></label>
        <el-input
          v-model="transitionNote"
          type="textarea"
          :rows="3"
          maxlength="500"
          show-word-limit
          resize="none"
          :placeholder="transitionTarget === 'CANCELLED' ? '建议说明取消原因，便于后续追溯…' : '补充本次状态变更的上下文…'"
        />
      </div>
      <template #footer>
        <el-button :disabled="transitionSubmitting" @click="showTransitionDialog = false">取消</el-button>
        <el-button type="primary" :loading="transitionSubmitting" @click="confirmTransition">
          确认流转
        </el-button>
      </template>
    </el-dialog>
  </el-drawer>
</template>

<style scoped>
.drawer-shell {
  display: flex;
  flex-direction: column;
  height: 100vh;
  overflow: hidden;
}

.drawer-hero {
  position: relative;
  flex: 0 0 auto;
  padding: 22px 26px 24px;
  overflow: hidden;
  color: #fff;
  background:
    radial-gradient(circle at 88% 18%, rgba(34, 211, 238, 0.2), transparent 34%),
    radial-gradient(circle at 18% 110%, rgba(99, 102, 241, 0.45), transparent 45%),
    linear-gradient(135deg, #111b2f, #0b1220 70%);
}

.hero-grid {
  position: absolute;
  inset: 0;
  opacity: 0.24;
  background-image:
    linear-gradient(rgba(148, 163, 184, 0.13) 1px, transparent 1px),
    linear-gradient(90deg, rgba(148, 163, 184, 0.13) 1px, transparent 1px);
  background-size: 30px 30px;
  mask-image: linear-gradient(120deg, transparent 25%, #000 100%);
}

.hero-top,
.hero-title-row,
.hero-badges,
.hero-progress {
  position: relative;
  z-index: 1;
}

.hero-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.hero-no {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 8px;
  border: 1px solid rgba(255, 255, 255, 0.12);
  border-radius: 6px;
  color: #a5b4fc;
  background: rgba(255, 255, 255, 0.06);
  font-family: "SFMono-Regular", Consolas, monospace;
  font-size: 10.5px;
  letter-spacing: 0.04em;
}

.hero-close {
  display: grid;
  width: 32px;
  height: 32px;
  padding: 0;
  border: 1px solid rgba(255, 255, 255, 0.12);
  border-radius: 9px;
  color: #cbd5e1;
  background: rgba(255, 255, 255, 0.05);
  cursor: pointer;
  place-items: center;
  transition: background 0.16s ease;
}

.hero-close:hover {
  background: rgba(255, 255, 255, 0.12);
}

.hero-close svg {
  width: 17px;
  height: 17px;
}

.hero-title-row {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  margin: 16px 0 12px;
}

.hero-title-row h2 {
  flex: 1;
  max-width: 520px;
  color: #f8fafc;
  font-size: 22px;
  font-weight: 720;
  letter-spacing: -0.03em;
  line-height: 1.38;
  overflow-wrap: anywhere;
}

.hero-edit {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 5px;
  height: 30px;
  padding: 0 10px;
  border: 1px solid rgba(255, 255, 255, 0.16);
  border-radius: 8px;
  color: #cbd5e1;
  background: rgba(255, 255, 255, 0.08);
  font-size: 11.5px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.16s ease;
}

.hero-edit:hover {
  color: #fff;
  background: rgba(255, 255, 255, 0.15);
}

.hero-edit svg {
  width: 13px;
  height: 13px;
}

.hero-badges {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.hero-badges :deep(.status-tag),
.hero-badges :deep(.priority-tag) {
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.12);
}

.overdue-badge {
  padding: 3px 8px;
  border: 1px solid rgba(248, 113, 113, 0.26);
  border-radius: 999px;
  color: #fca5a5;
  background: rgba(239, 68, 68, 0.12);
  font-size: 11px;
  font-weight: 650;
}

.hero-progress {
  margin-top: 20px;
}

.hero-progress__meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 7px;
  color: #94a3b8;
  font-size: 10.5px;
}

.hero-progress__meta strong {
  color: #c7d2fe;
  font-size: 11.5px;
}

.hero-progress__track {
  height: 4px;
  overflow: hidden;
  border-radius: 99px;
  background: rgba(255, 255, 255, 0.12);
}

.hero-progress__track span {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #818cf8, #22d3ee);
  transition: width 0.4s ease;
}

.drawer-tabs {
  display: flex;
  flex: 0 0 auto;
  gap: 4px;
  padding: 0 22px;
  border-bottom: 1px solid var(--tf-border);
  background: #fff;
}

.drawer-tab {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 50px;
  padding: 0 12px;
  border: none;
  color: #7b879b;
  background: transparent;
  font-size: 12.5px;
  font-weight: 620;
  cursor: pointer;
}

.drawer-tab::after {
  position: absolute;
  right: 12px;
  bottom: 0;
  left: 12px;
  height: 2px;
  border-radius: 2px 2px 0 0;
  background: transparent;
  content: "";
}

.drawer-tab:hover {
  color: #334155;
}

.drawer-tab.is-active {
  color: var(--tf-primary);
}

.drawer-tab.is-active::after {
  background: var(--tf-primary);
}

.tab-count {
  min-width: 17px;
  height: 17px;
  padding: 0 4px;
  border-radius: 999px;
  color: #64748b;
  background: #f1f5f9;
  font-size: 10px;
  line-height: 17px;
  text-align: center;
}

.drawer-tab.is-active .tab-count {
  color: var(--tf-primary);
  background: #eef2ff;
}

.drawer-scroll {
  flex: 1;
  overflow-y: auto;
  padding: 22px 24px 40px;
  background: #fbfcfe;
}

.meta-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
  margin-bottom: 14px;
}

.meta-item {
  display: flex;
  align-items: flex-start;
  gap: 11px;
  min-width: 0;
  padding: 13px;
  border: 1px solid #edf1f7;
  border-radius: 13px;
  background: #fff;
}

.meta-icon {
  display: grid;
  flex: 0 0 auto;
  width: 32px;
  height: 32px;
  place-items: center;
  border-radius: 9px;
  color: #4f46e5;
  background: #eef2ff;
}

.meta-icon svg {
  width: 17px;
  height: 17px;
}

.meta-icon--cyan {
  color: #0e7490;
  background: #ecfeff;
}

.meta-icon--amber {
  color: #b45309;
  background: #fffbeb;
}

.meta-icon--red {
  color: #b91c1c;
  background: #fef2f2;
}

.meta-item > div {
  min-width: 0;
}

.meta-item small {
  display: block;
  margin-bottom: 3px;
  color: #94a3b8;
  font-size: 10px;
}

.meta-item strong {
  display: block;
  color: #334155;
  font-size: 12.5px;
  font-weight: 650;
}

.meta-item strong.is-danger {
  color: #dc2626;
}

.meta-item em {
  display: block;
  margin-top: 2px;
  color: #94a3b8;
  font-size: 10px;
  font-style: normal;
}

.meta-user {
  display: flex;
  align-items: center;
  gap: 6px;
  color: #334155;
  font-size: 12.5px;
  font-weight: 650;
}

.meta-muted {
  color: #94a3b8 !important;
  font-weight: 500 !important;
}

.detail-section {
  padding: 18px;
  margin-bottom: 12px;
  border: 1px solid #edf1f7;
  border-radius: 15px;
  background: #fff;
}

.detail-section--last {
  margin-bottom: 0;
}

.section-label {
  margin-bottom: 10px;
  color: #334155;
  font-size: 11px;
  font-weight: 720;
  letter-spacing: 0.045em;
}

.section-note {
  margin-top: -5px;
  margin-bottom: 12px;
  color: #94a3b8;
  font-size: 11px;
  line-height: 1.55;
}

.description-box p {
  color: #475569;
  font-size: 12.5px;
  line-height: 1.8;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.description-box--empty {
  padding: 14px;
  border: 1px dashed #e2e8f0;
  border-radius: 9px;
  color: #94a3b8;
  font-size: 11.5px;
}

.status-flow-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.flow-cancelled {
  padding: 3px 8px;
  border-radius: 999px;
  color: #64748b;
  background: #f1f5f9;
  font-size: 10px;
  font-weight: 600;
}

.flow-track {
  display: flex;
  align-items: flex-start;
  margin: 6px 0 16px;
}

.flow-step {
  position: relative;
  display: flex;
  flex: 1;
  align-items: center;
  flex-direction: column;
  gap: 5px;
}

.flow-node {
  position: relative;
  z-index: 1;
  display: grid;
  width: 25px;
  height: 25px;
  border: 1px solid #e2e8f0;
  border-radius: 50%;
  color: #94a3b8;
  background: #fff;
  font-size: 10px;
  font-weight: 700;
  place-items: center;
}

.flow-node svg {
  width: 12px;
  height: 12px;
}

.flow-label {
  color: #94a3b8;
  font-size: 10.5px;
  white-space: nowrap;
}

.flow-step.is-done .flow-node {
  border-color: #c7d2fe;
  color: #4f46e5;
  background: #eef2ff;
}

.flow-step.is-done .flow-label {
  color: #6366f1;
}

.flow-step.is-active .flow-node {
  border-color: #4f46e5;
  color: #fff;
  background: linear-gradient(135deg, #4f46e5, #6366f1);
  box-shadow: 0 0 0 4px rgba(79, 70, 229, 0.1);
}

.flow-step.is-active .flow-label {
  color: #312e81;
  font-weight: 700;
}

.flow-line {
  position: absolute;
  top: 12px;
  left: calc(50% + 17px);
  width: calc(100% - 34px);
  height: 1px;
  background: #e9edf5;
}

.flow-step.is-done .flow-line {
  background: #c7d2fe;
}

.transition-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  padding-top: 2px;
}

.transition-actions :deep(.el-button) {
  margin-left: 0;
}

.transition-danger {
  --el-button-text-color: #b91c1c;
  --el-button-border-color: #fecaca;
  --el-button-hover-text-color: #991b1b;
  --el-button-hover-bg-color: #fef2f2;
  --el-button-hover-border-color: #fca5a5;
}

.transition-ghost {
  --el-button-text-color: #64748b;
}

.transition-hint {
  margin-top: 4px;
  color: #94a3b8;
  font-size: 11px;
}

.mini-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  color: #94a3b8;
  font-size: 10.5px;
}

.mini-meta i {
  width: 3px;
  height: 3px;
  border-radius: 50%;
  background: #cbd5e1;
}

/* Comments */
.comment-composer {
  display: flex;
  gap: 11px;
  padding: 15px;
  margin-bottom: 18px;
  border: 1px solid #e8edf6;
  border-radius: 15px;
  background: #fff;
}

.composer-main {
  flex: 1;
  min-width: 0;
}

.composer-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 8px;
}

.composer-footer span {
  color: #b0bac8;
  font-size: 10px;
}

.comment-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.comment-item {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}

.comment-body {
  flex: 1;
  min-width: 0;
  padding: 12px 13px;
  border: 1px solid #edf1f7;
  border-radius: 4px 13px 13px 13px;
  background: #fff;
}

.comment-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 7px;
}

.comment-head strong {
  color: #334155;
  font-size: 12px;
  font-weight: 680;
}

.comment-head span {
  color: #94a3b8;
  font-size: 10px;
}

.comment-head time {
  margin-left: auto;
  color: #b0bac8;
  font-size: 10px;
}

.comment-delete {
  display: grid;
  width: 22px;
  height: 22px;
  padding: 0;
  border: none;
  border-radius: 5px;
  color: #b0bac8;
  background: transparent;
  cursor: pointer;
  place-items: center;
}

.comment-delete:hover {
  color: #dc2626;
  background: #fef2f2;
}

.comment-delete svg {
  width: 13px;
  height: 13px;
}

.comment-body p {
  margin-top: 6px;
  color: #475569;
  font-size: 12.5px;
  line-height: 1.7;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

/* Activity */
.activity-timeline {
  position: relative;
  padding-left: 4px;
}

.activity-timeline::before {
  position: absolute;
  top: 10px;
  bottom: 14px;
  left: 17px;
  width: 1px;
  background: #e8edf6;
  content: "";
}

.activity-item {
  position: relative;
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding-bottom: 20px;
}

.activity-node {
  position: relative;
  z-index: 1;
  display: grid;
  flex: 0 0 auto;
  width: 27px;
  height: 27px;
  border: 3px solid #fbfcfe;
  border-radius: 50%;
  color: #6366f1;
  background: #eef2ff;
  place-items: center;
}

.activity-node svg {
  width: 13px;
  height: 13px;
}

.activity-node--cyan {
  color: #0e7490;
  background: #ecfeff;
}

.activity-node--amber {
  color: #b45309;
  background: #fffbeb;
}

.activity-node--red {
  color: #b91c1c;
  background: #fef2f2;
}

.activity-node--slate {
  color: #64748b;
  background: #f1f5f9;
}

.activity-content {
  flex: 1;
  min-width: 0;
  padding-top: 1px;
}

.activity-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  color: #94a3b8;
  font-size: 11px;
}

.activity-head strong {
  color: #334155;
  font-weight: 650;
}

.activity-head time {
  margin-left: auto;
  color: #b0bac8;
  font-size: 10px;
}

.activity-detail {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 5px 8px;
  margin-top: 7px;
  border: 1px solid #edf1f7;
  border-radius: 7px;
  color: #64748b;
  background: #fff;
  font-size: 10.5px;
}

.activity-detail svg {
  width: 13px;
  height: 13px;
  color: #a5b4fc;
}

.activity-note {
  margin-top: 6px;
  padding: 9px 11px;
  border-radius: 4px 10px 10px 10px;
  color: #64748b;
  background: #f5f7fb;
  font-size: 11.5px;
  line-height: 1.65;
  white-space: pre-wrap;
}

.activity-date {
  display: block;
  margin-top: 5px;
  color: #b0bac8;
  font-size: 9.5px;
}

/* Files */
.files-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
}

.files-head .section-label {
  margin-bottom: 4px;
}

.upload-progress {
  height: 3px;
  margin: -6px 0 12px;
  overflow: hidden;
  border-radius: 99px;
  background: #eef2ff;
}

.upload-progress span {
  display: block;
  height: 100%;
  background: linear-gradient(90deg, #6366f1, #22d3ee);
  transition: width 0.2s ease;
}

.file-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.file-item {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 10px 12px;
  border: 1px solid #edf1f7;
  border-radius: 11px;
  background: #fff;
  transition: border-color 0.16s ease, box-shadow 0.16s ease;
}

.file-item:hover {
  border-color: #dbe4f1;
  box-shadow: 0 8px 18px -16px rgba(15, 23, 42, 0.3);
}

.file-icon {
  display: grid;
  flex: 0 0 auto;
  width: 37px;
  height: 42px;
  border-radius: 8px;
  color: #64748b;
  background: #f1f5f9;
  font-size: 8.5px;
  font-weight: 750;
  letter-spacing: -0.02em;
  place-items: center;
}

.file-icon--image {
  color: #0e7490;
  background: #ecfeff;
}

.file-icon--sheet {
  color: #047857;
  background: #ecfdf5;
}

.file-icon--doc {
  color: #4f46e5;
  background: #eef2ff;
}

.file-icon--archive {
  color: #b45309;
  background: #fffbeb;
}

.file-info {
  flex: 1;
  min-width: 0;
}

.file-info strong {
  display: block;
  overflow: hidden;
  color: #334155;
  font-size: 11.5px;
  font-weight: 620;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.file-info div {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-top: 3px;
  color: #94a3b8;
  font-size: 9.5px;
}

.file-info i {
  width: 2px;
  height: 2px;
  border-radius: 50%;
  background: #cbd5e1;
}

.file-actions {
  display: flex;
  gap: 2px;
}

.file-actions button {
  display: grid;
  width: 28px;
  height: 28px;
  padding: 0;
  border: none;
  border-radius: 7px;
  color: #94a3b8;
  background: transparent;
  cursor: pointer;
  place-items: center;
}

.file-actions button:hover {
  color: var(--tf-primary);
  background: #eef2ff;
}

.file-actions button.is-danger:hover {
  color: #dc2626;
  background: #fef2f2;
}

.file-actions button:disabled {
  opacity: 0.45;
}

.file-actions svg {
  width: 16px;
  height: 16px;
}

/* Dialogs and states */
.transition-dialog p {
  margin-bottom: 14px;
  color: #64748b;
  font-size: 11.5px;
  line-height: 1.65;
}

.transition-route {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 10px;
  margin-bottom: 10px;
  border-radius: 10px;
  background: #f8fafc;
}

.transition-route svg {
  width: 16px;
  height: 16px;
  color: #94a3b8;
}

.transition-dialog label {
  display: block;
  margin-bottom: 6px;
  color: #475569;
  font-size: 11px;
  font-weight: 620;
}

.transition-dialog label span {
  color: #94a3b8;
  font-weight: 400;
}

.drawer-loading {
  padding: 24px;
}

.drawer-hero--loading {
  min-height: 188px;
}

.skeleton-line {
  height: 10px;
  margin-bottom: 12px;
  border-radius: 6px;
  background: rgba(255, 255, 255, 0.1);
  animation: pulse 1.4s ease-in-out infinite;
}

.skeleton-line--sm {
  width: 28%;
}

.skeleton-line--lg {
  width: 78%;
  height: 23px;
  margin-top: 25px;
  background: rgba(255, 255, 255, 0.13);
}

.skeleton-line--md {
  width: 42%;
  margin-top: 18px;
}

@keyframes pulse {
  50% {
    opacity: 0.45;
  }
}

.drawer-hero--error {
  min-height: 190px;
  text-align: center;
}

.drawer-hero--error h2 {
  margin-top: 22px;
  color: #f8fafc;
  font-size: 18px;
}

.drawer-hero--error p {
  margin-top: 5px;
  color: #94a3b8;
  font-size: 12px;
}

.drawer-error-actions {
  display: flex;
  justify-content: center;
  gap: 8px;
  margin-top: -16px;
}

@media (max-width: 700px) {
  .drawer-hero {
    padding: 18px 18px 20px;
  }

  .hero-title-row h2 {
    font-size: 18px;
  }

  .drawer-tabs {
    padding: 0 10px;
    overflow-x: auto;
  }

  .drawer-tab {
    flex: 0 0 auto;
    padding: 0 10px;
  }

  .drawer-scroll {
    padding: 16px 14px 30px;
  }

  .meta-grid {
    grid-template-columns: 1fr;
  }

  .flow-label {
    font-size: 9.5px;
  }

  .files-head {
    flex-direction: column;
  }
}
</style>
