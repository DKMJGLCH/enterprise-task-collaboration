<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  ElMessage,
  ElMessageBox,
  type UploadInstance,
  type UploadRawFile,
  type UploadRequestOptions,
} from 'element-plus'
import { Search, UploadFilled } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import UserAvatar from '@/components/UserAvatar.vue'
import EmptyState from '@/components/EmptyState.vue'
import {
  downloadFile,
  listFileItems,
  removeFile,
  uploadFile,
} from '@/api/platform'
import { useAuthStore } from '@/stores/auth'
import {
  ALLOWED_FILE_EXTENSIONS,
  PAGE_SIZES,
} from '@/utils/constants'
import { formatDateTime, fromNow } from '@/utils/date'
import { fileExtension, formatFileSize } from '@/utils/format'
import type { FileItem } from '@/types'

const router = useRouter()
const auth = useAuthStore()
const uploadRef = ref<UploadInstance>()
const files = ref<FileItem[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const keyword = ref('')
const loading = ref(false)
const uploading = ref(false)
const uploadProgress = ref(0)
const downloadingId = ref<number | null>(null)

const canUpload = computed(() => auth.hasPermission('FILE_UPLOAD'))
const canDelete = computed(() => auth.hasPermission('FILE_DELETE'))
const scopeLabel = computed(() =>
  auth.hasRole('ADMIN') || auth.hasRole('MANAGER')
    ? '团队全部文件'
    : '我上传的文件',
)

onMounted(() => {
  void loadFiles()
})

async function loadFiles() {
  loading.value = true
  try {
    const result = await listFileItems({
      page: page.value,
      size: size.value,
      keyword: keyword.value.trim() || undefined,
    })
    files.value = result.items
    total.value = result.total
    if (result.total > 0 && page.value > result.totalPages) {
      page.value = Math.max(1, result.totalPages)
      await loadFiles()
    }
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  void loadFiles()
}

function resetSearch() {
  keyword.value = ''
  page.value = 1
  void loadFiles()
}

function beforeUpload(rawFile: UploadRawFile) {
  const ext = fileExtension(rawFile.name)
  if (!ALLOWED_FILE_EXTENSIONS.split(',').includes(ext)) {
    ElMessage.warning(`不支持该文件类型，允许上传：${ALLOWED_FILE_EXTENSIONS}`)
    return false
  }
  if (rawFile.size > 20 * 1024 * 1024) {
    ElMessage.warning('单个文件不能超过 20MB')
    return false
  }
  return true
}

async function handleUpload(options: UploadRequestOptions) {
  uploading.value = true
  uploadProgress.value = 0
  try {
    await uploadFile(options.file as File, null, (percent) => {
      uploadProgress.value = percent
    })
    ElMessage.success('文件上传成功')
    uploadRef.value?.clearFiles()
    page.value = 1
    await loadFiles()
  } finally {
    uploading.value = false
    uploadProgress.value = 0
  }
}

function triggerUpload() {
  const input = uploadRef.value?.$el?.querySelector('input[type=file]') as HTMLInputElement | undefined
  input?.click()
}

async function handleDownload(file: FileItem) {
  downloadingId.value = file.id
  try {
    await downloadFile(file)
  } finally {
    downloadingId.value = null
  }
}

async function handleDelete(file: FileItem) {
  try {
    await ElMessageBox.confirm(`确定删除「${file.originalName}」吗？`, '删除文件', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  await removeFile(file.id)
  ElMessage.success('文件已删除')
  await loadFiles()
}

function canDeleteFile(file: FileItem): boolean {
  return canDelete.value && (auth.hasRole('ADMIN') || auth.hasRole('MANAGER') || file.uploader.id === auth.user?.id)
}

function openTask(taskId?: number | null) {
  if (taskId) router.push({ path: '/tasks', query: { task: String(taskId) } })
}

function fileKind(name: string): string {
  const ext = fileExtension(name)
  if (['png', 'jpg', 'jpeg', 'gif', 'webp'].includes(ext)) return 'image'
  if (['xls', 'xlsx', 'csv'].includes(ext)) return 'sheet'
  if (['doc', 'docx', 'txt', 'md', 'pdf'].includes(ext)) return 'doc'
  if (['zip', 'rar'].includes(ext)) return 'archive'
  return 'file'
}

function pageChange(value: number) {
  page.value = value
  void loadFiles()
}

function sizeChange(value: number) {
  size.value = value
  page.value = 1
  void loadFiles()
}
</script>

<template>
  <div class="tf-page files-page">
    <PageHeader
      kicker="Shared assets"
      title="文件中心"
      description="方案、交付物与协作资料集中沉淀。文件直接关联任务上下文，让团队少一次寻找，多一次推进。"
    >
      <template #actions>
        <el-button v-if="canUpload" type="primary" @click="triggerUpload">
          <el-icon><UploadFilled /></el-icon>
          上传文件
        </el-button>
      </template>
    </PageHeader>

    <section class="file-hero">
      <div class="surface-card upload-card">
        <el-upload
          ref="uploadRef"
          class="file-uploader"
          drag
          multiple
          :show-file-list="false"
          :http-request="handleUpload"
          :before-upload="beforeUpload"
          :disabled="!canUpload || uploading"
          :accept="ALLOWED_FILE_EXTENSIONS.split(',').map((ext) => `.${ext}`).join(',')"
        >
          <div class="upload-inner">
            <span class="upload-icon">
              <svg viewBox="0 0 32 32" fill="none">
                <path d="M7 22.5v2A2.5 2.5 0 009.5 27h13a2.5 2.5 0 002.5-2.5v-2" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/>
                <path d="M16 21V6M9.8 12.2L16 6l6.2 6.2" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>
              </svg>
            </span>
            <div>
              <strong>{{ uploading ? `正在上传 ${uploadProgress}%` : '拖拽文件到此处，或点击上传' }}</strong>
              <p>支持方案、文档、表格与压缩包，单个文件不超过 20MB</p>
            </div>
            <span class="upload-action">{{ uploading ? '上传中…' : '选择文件' }}</span>
          </div>
          <div v-if="uploading" class="upload-bar">
            <span :style="{ width: `${uploadProgress}%` }" />
          </div>
        </el-upload>
      </div>

      <div class="surface-card file-spec">
        <div class="spec-head">
          <span class="spec-icon">
            <svg viewBox="0 0 22 22" fill="none"><path d="M11 3l7 2.8v5c0 4.2-2.8 7.2-7 8.7-4.2-1.5-7-4.5-7-8.7v-5L11 3z" stroke="currentColor" stroke-width="1.4" stroke-linejoin="round"/><path d="M7.8 10.6l2.2 2.2 4.4-4.4" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" stroke-linejoin="round"/></svg>
          </span>
          <div>
            <strong>安全文件空间</strong>
            <p>按权限隔离 · 下载需认证</p>
          </div>
        </div>
        <div class="spec-stats">
          <div>
            <span>当前视图</span>
            <strong>{{ total }}</strong>
            <small>个文件</small>
          </div>
          <div>
            <span>数据范围</span>
            <strong class="spec-scope">{{ scopeLabel }}</strong>
          </div>
        </div>
        <div class="spec-allowed">
          <span>允许格式</span>
          <div>
            <i v-for="ext in ALLOWED_FILE_EXTENSIONS.split(',')" :key="ext">{{ ext }}</i>
          </div>
        </div>
      </div>
    </section>

    <div class="filter-bar">
      <el-input
        v-model="keyword"
        class="filter-bar__grow file-search"
        placeholder="搜索文件名…"
        clearable
        :prefix-icon="Search"
        @keyup.enter="search"
        @clear="resetSearch"
      />
      <el-button type="primary" plain @click="search">搜索</el-button>
      <el-button text @click="resetSearch">重置</el-button>
      <div class="filter-spacer" />
      <span class="toolbar-count">共 <strong>{{ total }}</strong> 个文件</span>
    </div>

    <section class="surface-card file-table-card" v-loading="loading">
      <el-table :data="files">
        <el-table-column label="文件名称" min-width="310">
          <template #default="{ row }">
            <div class="file-name-cell">
              <span class="file-badge" :class="`file-badge--${fileKind(row.originalName)}`">
                {{ fileExtension(row.originalName).slice(0, 4).toUpperCase() }}
              </span>
              <div class="file-name-copy">
                <strong :title="row.originalName">{{ row.originalName }}</strong>
                <span>{{ formatFileSize(row.sizeBytes) }} · {{ row.contentType || '未知类型' }}</span>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="关联任务" width="170">
          <template #default="{ row }">
            <button v-if="row.taskId" class="task-link" @click="openTask(row.taskId)">
              <span>{{ row.taskNo }}</span>
              <svg viewBox="0 0 14 14" fill="none"><path d="M5 3h6v6M11 3L3 11" stroke="currentColor" stroke-width="1.2" stroke-linecap="round" stroke-linejoin="round"/></svg>
            </button>
            <span v-else class="no-task">未关联任务</span>
          </template>
        </el-table-column>
        <el-table-column label="上传人" width="140">
          <template #default="{ row }">
            <div class="uploader-cell">
              <UserAvatar :name="row.uploader.realName" :avatar="row.uploader.avatar" :seed="row.uploader.id" :size="25" />
              <span>{{ row.uploader.realName }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="上传时间" width="142">
          <template #default="{ row }">
            <div class="time-cell">
              <strong>{{ fromNow(row.createdAt) }}</strong>
              <span>{{ formatDateTime(row.createdAt, 'YYYY-MM-DD HH:mm') }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="116" align="right">
          <template #default="{ row }">
            <div class="file-actions">
              <el-tooltip content="下载文件" placement="top" :show-after="350">
                <button class="file-action" :disabled="downloadingId === row.id" @click="handleDownload(row)">
                  <svg viewBox="0 0 18 18" fill="none"><path d="M9 3v8M5.8 8.2L9 11.4l3.2-3.2M3.5 14.5h11" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" stroke-linejoin="round"/></svg>
                </button>
              </el-tooltip>
              <el-tooltip v-if="canDeleteFile(row)" content="删除文件" placement="top" :show-after="350">
                <button class="file-action file-action--danger" @click="handleDelete(row)">
                  <svg viewBox="0 0 18 18" fill="none"><path d="M4 5.5h10M7 5.5V4h4v1.5M5.5 5.5L6 14h6l.5-8.5" stroke="currentColor" stroke-width="1.3" stroke-linecap="round" stroke-linejoin="round"/></svg>
                </button>
              </el-tooltip>
            </div>
          </template>
        </el-table-column>
        <template #empty>
          <EmptyState
            :title="keyword ? '没有找到匹配文件' : '文件空间还是空的'"
            :description="keyword ? '试试其他关键词，或清空搜索条件。' : '上传第一份团队资料，让重要的上下文不再散落在聊天窗口里。'"
          >
            <el-button v-if="canUpload && !keyword" type="primary" size="small" @click="triggerUpload">上传文件</el-button>
          </EmptyState>
        </template>
      </el-table>

      <div v-if="total > 0" class="file-footer">
        <span class="file-footer__hint">
          <svg viewBox="0 0 16 16" fill="none"><rect x="3" y="7" width="10" height="6" rx="1.4" stroke="currentColor" stroke-width="1.2"/><path d="M5.5 7V5.5a2.5 2.5 0 015 0V7" stroke="currentColor" stroke-width="1.2"/></svg>
          文件下载均经过 JWT 权限校验
        </span>
        <el-pagination
          background
          layout="sizes, prev, pager, next"
          :total="total"
          :current-page="page"
          :page-size="size"
          :page-sizes="PAGE_SIZES"
          @current-change="pageChange"
          @size-change="sizeChange"
        />
      </div>
    </section>

    <div class="mobile-file-list" v-loading="loading">
      <article v-for="file in files" :key="file.id" class="mobile-file-card">
        <span class="file-badge" :class="`file-badge--${fileKind(file.originalName)}`">
          {{ fileExtension(file.originalName).slice(0, 4).toUpperCase() }}
        </span>
        <div class="mobile-file-copy">
          <strong>{{ file.originalName }}</strong>
          <span>{{ formatFileSize(file.sizeBytes) }} · {{ file.uploader.realName }} · {{ fromNow(file.createdAt) }}</span>
          <button v-if="file.taskId" class="task-link" @click="openTask(file.taskId)">{{ file.taskNo }}</button>
        </div>
        <div class="mobile-file-actions">
          <button class="file-action" @click="handleDownload(file)">
            <svg viewBox="0 0 18 18" fill="none"><path d="M9 3v8M5.8 8.2L9 11.4l3.2-3.2M3.5 14.5h11" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" stroke-linejoin="round"/></svg>
          </button>
          <button v-if="canDeleteFile(file)" class="file-action file-action--danger" @click="handleDelete(file)">
            <svg viewBox="0 0 18 18" fill="none"><path d="M4 5.5h10M7 5.5V4h4v1.5M5.5 5.5L6 14h6l.5-8.5" stroke="currentColor" stroke-width="1.3" stroke-linecap="round" stroke-linejoin="round"/></svg>
          </button>
        </div>
      </article>
      <EmptyState v-if="!loading && !files.length" title="暂无文件" description="上传团队资料，建立可复用的协作资产库。" />
      <div v-if="total > 0" class="mobile-pagination">
        <el-pagination
          background
          layout="prev, pager, next"
          :total="total"
          :current-page="page"
          :page-size="size"
          @current-change="pageChange"
        />
      </div>
    </div>
  </div>
</template>

<style scoped>
.file-hero {
  display: grid;
  grid-template-columns: minmax(0, 1.65fr) minmax(300px, 0.9fr);
  gap: 14px;
}

.upload-card {
  overflow: hidden;
}

.file-uploader {
  display: block;
  width: 100%;
  height: 100%;
}

.file-uploader :deep(.el-upload) {
  display: block;
  width: 100%;
  border: none;
}

.file-uploader :deep(.el-upload-dragger) {
  display: flex;
  align-items: center;
  width: 100%;
  height: 100%;
  min-height: 175px;
  padding: 0;
  border: 1px dashed #d9e2f2;
  border-radius: 19px;
  background:
    radial-gradient(circle at 86% 20%, rgba(99, 102, 241, 0.05), transparent 32%),
    linear-gradient(145deg, #fbfcff, #fff);
  transition: border-color 0.18s ease, background 0.18s ease;
}

.file-uploader :deep(.el-upload-dragger:hover),
.file-uploader :deep(.el-upload-dragger.is-dragover) {
  border-color: #a5b4fc;
  background: #fafbff;
}

.upload-inner {
  display: flex;
  align-items: center;
  width: 100%;
  gap: 16px;
  padding: 30px 34px;
  text-align: left;
}

.upload-icon {
  display: grid;
  flex: 0 0 auto;
  width: 56px;
  height: 56px;
  border-radius: 16px;
  color: #6366f1;
  background: linear-gradient(145deg, #eef2ff, #f8faff);
  box-shadow: inset 0 0 0 1px #e7eaff;
  place-items: center;
}

.upload-icon svg {
  width: 27px;
  height: 27px;
}

.upload-inner strong {
  color: #263449;
  font-size: 14.5px;
  font-weight: 680;
}

.upload-inner p {
  margin-top: 4px;
  color: #94a3b8;
  font-size: 10.5px;
}

.upload-action {
  padding: 7px 12px;
  margin-left: auto;
  border: 1px solid #e0e7ff;
  border-radius: 8px;
  color: #4f46e5;
  background: #fff;
  font-size: 10.5px;
  font-weight: 600;
  white-space: nowrap;
}

.upload-bar {
  height: 3px;
  margin: -3px 20px 0;
  overflow: hidden;
  border-radius: 99px;
  background: #eef2ff;
}

.upload-bar span {
  display: block;
  height: 100%;
  background: linear-gradient(90deg, #6366f1, #22d3ee);
  transition: width 0.2s ease;
}

.file-spec {
  display: flex;
  justify-content: space-between;
  padding: 19px 20px;
  flex-direction: column;
}

.spec-head {
  display: flex;
  align-items: center;
  gap: 10px;
}

.spec-icon {
  display: grid;
  width: 34px;
  height: 34px;
  border-radius: 9px;
  color: #0f766e;
  background: #f0fdfa;
  place-items: center;
}

.spec-icon svg {
  width: 18px;
  height: 18px;
}

.spec-head strong {
  display: block;
  color: #334155;
  font-size: 11.5px;
  font-weight: 650;
}

.spec-head p {
  margin-top: 1px;
  color: #94a3b8;
  font-size: 9px;
}

.spec-stats {
  display: flex;
  gap: 0;
  padding: 13px 0;
  margin: 13px 0;
  border-top: 1px solid #f1f4f9;
  border-bottom: 1px solid #f1f4f9;
}

.spec-stats > div {
  flex: 1;
  min-width: 0;
}

.spec-stats > div + div {
  padding-left: 15px;
  border-left: 1px solid #f1f4f9;
}

.spec-stats span {
  display: block;
  color: #9aa6b8;
  font-size: 8.5px;
}

.spec-stats strong {
  display: inline-block;
  margin-top: 1px;
  color: #1e293b;
  font-size: 22px;
  font-weight: 740;
  letter-spacing: -0.03em;
}

.spec-stats .spec-scope {
  display: block;
  margin-top: 3px;
  overflow: hidden;
  font-size: 11px;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.spec-stats small {
  margin-left: 3px;
  color: #94a3b8;
  font-size: 8px;
}

.spec-allowed > span {
  display: block;
  margin-bottom: 6px;
  color: #9aa6b8;
  font-size: 8.5px;
}

.spec-allowed > div {
  display: flex;
  flex-wrap: wrap;
  gap: 3px;
  max-height: 47px;
  overflow: hidden;
}

.spec-allowed i {
  padding: 1px 5px;
  border: 1px solid #edf1f7;
  border-radius: 4px;
  color: #8491a5;
  background: #fafbfd;
  font-family: "SFMono-Regular", Consolas, monospace;
  font-size: 7.5px;
  font-style: normal;
}

.file-search {
  max-width: 360px;
}

.file-table-card {
  overflow: hidden;
}

.file-name-cell {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.file-badge {
  display: grid;
  flex: 0 0 auto;
  width: 37px;
  height: 42px;
  border-radius: 8px;
  color: #64748b;
  background: #f1f5f9;
  font-size: 8px;
  font-weight: 750;
  letter-spacing: -0.02em;
  place-items: center;
}

.file-badge--image {
  color: #0e7490;
  background: #ecfeff;
}

.file-badge--sheet {
  color: #047857;
  background: #ecfdf5;
}

.file-badge--doc {
  color: #4f46e5;
  background: #eef2ff;
}

.file-badge--archive {
  color: #b45309;
  background: #fffbeb;
}

.file-name-copy {
  min-width: 0;
}

.file-name-copy strong {
  display: block;
  overflow: hidden;
  color: #263449;
  font-size: 11.5px;
  font-weight: 590;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.file-name-copy span {
  display: block;
  margin-top: 2px;
  color: #a0acbd;
  font-size: 8.5px;
}

.task-link {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px 7px;
  border: 1px solid #eef2ff;
  border-radius: 5px;
  color: #6366f1;
  background: #f8faff;
  font-family: "SFMono-Regular", Consolas, monospace;
  font-size: 8px;
  cursor: pointer;
}

.task-link:hover {
  border-color: #c7d2fe;
  background: #eef2ff;
}

.task-link svg {
  width: 10px;
  height: 10px;
}

.no-task {
  color: #aab4c3;
  font-size: 9.5px;
}

.uploader-cell {
  display: flex;
  align-items: center;
  gap: 6px;
  color: #536278;
  font-size: 10px;
}

.time-cell strong {
  display: block;
  color: #6d7d93;
  font-size: 9.5px;
  font-weight: 500;
}

.time-cell span {
  display: block;
  margin-top: 1px;
  color: #aab4c3;
  font-size: 8px;
}

.file-actions {
  display: flex;
  justify-content: flex-end;
  gap: 2px;
}

.file-action {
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

.file-action:hover {
  color: var(--tf-primary);
  background: #eef2ff;
}

.file-action--danger:hover {
  color: #dc2626;
  background: #fef2f2;
}

.file-action:disabled {
  opacity: 0.4;
}

.file-action svg {
  width: 16px;
  height: 16px;
}

.file-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 18px 2px;
  border-top: 1px solid #f1f4f9;
}

.file-footer__hint {
  display: flex;
  align-items: center;
  gap: 5px;
  color: #b0bac8;
  font-size: 8.5px;
}

.file-footer__hint svg {
  width: 12px;
  height: 12px;
}

.file-footer :deep(.el-pagination) {
  padding: 13px 4px;
}

.mobile-file-list {
  display: none;
}

@media (max-width: 1100px) {
  .file-hero {
    grid-template-columns: 1fr;
  }

  .file-spec {
    display: grid;
    grid-template-columns: 1fr 1.2fr 1fr;
    align-items: center;
    gap: 16px;
  }

  .spec-stats {
    padding: 0;
    margin: 0;
    border: none;
  }

  .spec-allowed {
    max-width: 260px;
  }

  .spec-allowed > div {
    max-height: none;
  }
}

@media (max-width: 760px) {
  .file-hero {
    gap: 9px;
  }

  .file-spec {
    display: none;
  }

  .upload-card {
    order: 1;
  }

  .upload-inner {
    gap: 12px;
    padding: 22px 18px;
  }

  .upload-icon {
    width: 46px;
    height: 46px;
    border-radius: 13px;
  }

  .upload-icon svg {
    width: 23px;
    height: 23px;
  }

  .upload-inner strong {
    font-size: 12px;
  }

  .upload-inner p {
    font-size: 9px;
  }

  .upload-action {
    display: none;
  }

  .file-table-card {
    display: none;
  }

  .mobile-file-list {
    display: flex;
    flex-direction: column;
    gap: 8px;
  }

  .mobile-file-card {
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 12px;
    border: 1px solid var(--tf-border);
    border-radius: 13px;
    background: #fff;
  }

  .mobile-file-copy {
    flex: 1;
    min-width: 0;
  }

  .mobile-file-copy strong {
    display: block;
    overflow: hidden;
    color: #334155;
    font-size: 11px;
    font-weight: 600;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .mobile-file-copy > span {
    display: block;
    margin-top: 3px;
    color: #9aa6b8;
    font-size: 8.5px;
  }

  .mobile-file-copy .task-link {
    margin-top: 4px;
  }

  .mobile-file-actions {
    display: flex;
    gap: 0;
  }

  .mobile-pagination {
    display: flex;
    justify-content: center;
    padding: 5px 0;
  }

  .file-footer {
    display: none;
  }
}
</style>
