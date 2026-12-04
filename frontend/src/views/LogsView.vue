<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import UserAvatar from '@/components/UserAvatar.vue'
import EmptyState from '@/components/EmptyState.vue'
import { getLogModules, listLogItems } from '@/api/platform'
import { PAGE_SIZES } from '@/utils/constants'
import { formatDateTime, fromNow } from '@/utils/date'
import { clip, prettyJson } from '@/utils/format'
import type { LogListParams, OperationLogItem } from '@/types'

const logs = ref<OperationLogItem[]>([])
const modules = ref<string[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const loading = ref(false)
const detailOpen = ref(false)
const activeLog = ref<OperationLogItem | null>(null)
const dateRange = ref<[string, string] | null>(null)

const filters = reactive<{
  keyword: string
  module: string
  success: boolean | ''
}>({
  keyword: '',
  module: '',
  success: '',
})

onMounted(async () => {
  await Promise.all([loadLogs(), loadModules()])
})

async function loadModules() {
  try {
    modules.value = await getLogModules()
  } catch {
    modules.value = []
  }
}

async function loadLogs() {
  loading.value = true
  try {
    const params: LogListParams = { page: page.value, size: size.value }
    if (filters.keyword.trim()) params.keyword = filters.keyword.trim()
    if (filters.module) params.module = filters.module
    if (filters.success !== '') params.success = filters.success
    if (dateRange.value) {
      params.startDate = dateRange.value[0]
      params.endDate = dateRange.value[1]
    }
    const result = await listLogItems(params)
    logs.value = result.items
    total.value = result.total
    if (result.total > 0 && page.value > result.totalPages) {
      page.value = Math.max(1, result.totalPages)
      await loadLogs()
    }
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  void loadLogs()
}

function resetFilters() {
  filters.keyword = ''
  filters.module = ''
  filters.success = ''
  dateRange.value = null
  page.value = 1
  void loadLogs()
}

function pageChange(value: number) {
  page.value = value
  void loadLogs()
}

function sizeChange(value: number) {
  size.value = value
  page.value = 1
  void loadLogs()
}

function openDetail(log: OperationLogItem) {
  activeLog.value = log
  detailOpen.value = true
}

function moduleTone(module: string): string {
  if (module === '认证') return 'amber'
  if (module === '任务管理') return 'indigo'
  if (module === '任务协作') return 'cyan'
  if (module === '文件中心') return 'green'
  if (module === '成员管理') return 'violet'
  return 'slate'
}

function methodTone(method?: string | null): string {
  if (method === 'POST') return 'post'
  if (method === 'PUT' || method === 'PATCH') return 'put'
  if (method === 'DELETE') return 'delete'
  return 'get'
}

function durationTone(ms: number): string {
  if (ms >= 500) return 'slow'
  if (ms >= 200) return 'medium'
  return 'fast'
}

async function copyParams() {
  if (!activeLog.value?.requestParams) return
  try {
    await navigator.clipboard.writeText(prettyJson(activeLog.value.requestParams))
    ElMessage.success('请求参数已复制')
  } catch {
    ElMessage.warning('当前浏览器不支持自动复制')
  }
}
</script>

<template>
  <div class="tf-page logs-page">
    <PageHeader
      kicker="Audit trail"
      title="操作日志"
      description="关键写操作全程留痕。谁、在什么时候、做了什么、结果如何，每一次审计都有据可查。"
    >
      <template #actions>
        <el-button :loading="loading" plain @click="loadLogs">
          <el-icon><Refresh /></el-icon>
          刷新日志
        </el-button>
      </template>
    </PageHeader>

    <div class="audit-banner">
      <div class="audit-banner__left">
        <span class="audit-shield">
          <svg viewBox="0 0 24 24" fill="none"><path d="M12 2.8l7.5 3.2v5.3c0 4.6-3.1 8-7.5 9.6-4.4-1.6-7.5-5-7.5-9.6V6L12 2.8z" stroke="currentColor" stroke-width="1.4" stroke-linejoin="round"/><path d="M8.8 11.9l2.2 2.2 4.4-4.4" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" stroke-linejoin="round"/></svg>
        </span>
        <div>
          <strong>全链路审计已开启</strong>
          <p>写操作自动记录数据变更轨迹，密码、令牌等敏感字段已自动脱敏。</p>
        </div>
      </div>
      <div class="audit-banner__chips">
        <span><i />实时写入</span>
        <span><i />敏感字段脱敏</span>
        <span><i />JWT 用户追踪</span>
      </div>
    </div>

    <div class="filter-bar">
      <el-input
        v-model="filters.keyword"
        class="filter-bar__grow log-search"
        placeholder="搜索操作人、操作或接口地址…"
        clearable
        :prefix-icon="Search"
        @keyup.enter="search"
        @clear="search"
      />
      <el-select v-model="filters.module" placeholder="全部模块" clearable class="filter-select" @change="search">
        <el-option v-for="module in modules" :key="module" :label="module" :value="module" />
      </el-select>
      <el-select v-model="filters.success" placeholder="全部结果" clearable class="filter-select" @change="search">
        <el-option label="执行成功" :value="true" />
        <el-option label="执行失败" :value="false" />
      </el-select>
      <el-date-picker
        v-model="dateRange"
        type="daterange"
        range-separator="至"
        start-placeholder="开始日期"
        end-placeholder="结束日期"
        value-format="YYYY-MM-DD"
        class="date-filter"
        :clearable="true"
        @change="search"
      />
      <el-button type="primary" plain @click="search">查询</el-button>
      <el-button text @click="resetFilters">重置</el-button>
      <div class="filter-spacer" />
      <span class="toolbar-count">共 <strong>{{ total }}</strong> 条记录</span>
    </div>

    <section class="surface-card log-table-card" v-loading="loading">
      <el-table :data="logs">
        <el-table-column label="操作时间" width="154">
          <template #default="{ row }">
            <div class="log-time">
              <strong>{{ fromNow(row.createdAt) }}</strong>
              <span>{{ formatDateTime(row.createdAt, 'YYYY-MM-DD HH:mm:ss') }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="操作人" width="138">
          <template #default="{ row }">
            <div class="log-user">
              <UserAvatar :name="row.username || 'system'" :seed="row.username || row.id" :size="26" />
              <div>
                <strong>{{ row.username || '系统' }}</strong>
                <span>{{ row.ip || '—' }}</span>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="模块" width="102">
          <template #default="{ row }">
            <span class="module-badge" :class="`module-badge--${moduleTone(row.module)}`">{{ row.module }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作内容" width="146">
          <template #default="{ row }">
            <span class="action-text">{{ row.action }}</span>
          </template>
        </el-table-column>
        <el-table-column label="请求" min-width="230">
          <template #default="{ row }">
            <div class="request-cell">
              <span class="method-badge" :class="`method-badge--${methodTone(row.requestMethod)}`">
                {{ row.requestMethod || '—' }}
              </span>
              <span class="request-uri" :title="row.requestUri || ''">{{ clip(row.requestUri || '—', 42) }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="耗时" width="84">
          <template #default="{ row }">
            <span class="duration" :class="`duration--${durationTone(row.durationMs)}`">{{ row.durationMs }} ms</span>
          </template>
        </el-table-column>
        <el-table-column label="结果" width="92">
          <template #default="{ row }">
            <span class="result-badge" :class="{ 'is-failed': !row.success }">
              <i />
              {{ row.success ? '成功' : '失败' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="" width="64" align="right">
          <template #default="{ row }">
            <button class="detail-button" @click="openDetail(row)">详情</button>
          </template>
        </el-table-column>
        <template #empty>
          <EmptyState
            :title="filters.keyword || filters.module ? '没有匹配的日志' : '暂无操作日志'"
            description="关键操作发生后会自动出现在这里，可调整搜索条件后再试。"
          />
        </template>
      </el-table>

      <div v-if="total > 0" class="log-footer">
        <span class="log-footer__hint">日志时间按服务器时区（Asia/Shanghai）记录</span>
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

    <div class="mobile-log-list" v-loading="loading">
      <article v-for="log in logs" :key="log.id" class="mobile-log-card" @click="openDetail(log)">
        <div class="mobile-log-top">
          <span class="module-badge" :class="`module-badge--${moduleTone(log.module)}`">{{ log.module }}</span>
          <span class="action-text">{{ log.action }}</span>
          <span class="result-badge" :class="{ 'is-failed': !log.success }"><i />{{ log.success ? '成功' : '失败' }}</span>
        </div>
        <div class="mobile-log-meta">
          <span>{{ log.username || '系统' }}</span>
          <span>{{ formatDateTime(log.createdAt, 'MM-DD HH:mm') }}</span>
          <span>{{ log.durationMs }}ms</span>
        </div>
        <p>{{ log.requestMethod }} {{ clip(log.requestUri || '—', 50) }}</p>
      </article>
      <EmptyState v-if="!loading && !logs.length" title="暂无日志" description="当前筛选范围内没有操作记录。" />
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

    <el-dialog v-model="detailOpen" width="620px" title="操作审计详情" align-center>
      <div v-if="activeLog" class="log-detail">
        <div class="detail-summary" :class="{ 'is-failed': !activeLog.success }">
          <span class="summary-icon">
            <svg v-if="activeLog.success" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="9" stroke="currentColor" stroke-width="1.5"/><path d="M7.5 12.2l3 3 6-6" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"/></svg>
            <svg v-else viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="9" stroke="currentColor" stroke-width="1.5"/><path d="M12 7.5v5.5M12 16.5v.1" stroke="currentColor" stroke-width="1.7" stroke-linecap="round"/></svg>
          </span>
          <div>
            <strong>{{ activeLog.success ? '操作执行成功' : '操作执行失败' }}</strong>
            <p>{{ activeLog.module }} · {{ activeLog.action }} · HTTP {{ activeLog.httpStatus }}</p>
          </div>
          <span class="summary-duration">{{ activeLog.durationMs }} ms</span>
        </div>

        <div class="detail-grid">
          <div>
            <span>操作人</span>
            <strong>{{ activeLog.username || '系统' }}</strong>
          </div>
          <div>
            <span>操作时间</span>
            <strong>{{ formatDateTime(activeLog.createdAt, 'YYYY-MM-DD HH:mm:ss') }}</strong>
          </div>
          <div>
            <span>来源 IP</span>
            <strong class="mono">{{ activeLog.ip || '—' }}</strong>
          </div>
          <div>
            <span>请求方法</span>
            <strong class="mono">{{ activeLog.requestMethod || '—' }}</strong>
          </div>
          <div class="detail-grid__full">
            <span>请求地址</span>
            <strong class="mono">{{ activeLog.requestUri || '—' }}</strong>
          </div>
          <div class="detail-grid__full">
            <span>User Agent</span>
            <strong class="detail-ua">{{ activeLog.userAgent || '—' }}</strong>
          </div>
        </div>

        <div v-if="activeLog.errorMessage" class="detail-error">
          <strong>错误信息</strong>
          <p>{{ activeLog.errorMessage }}</p>
        </div>

        <div class="detail-params">
          <div class="detail-params__head">
            <span>请求参数（已脱敏）</span>
            <button v-if="activeLog.requestParams" @click="copyParams">复制参数</button>
          </div>
          <pre>{{ prettyJson(activeLog.requestParams) }}</pre>
        </div>
      </div>
      <template #footer>
        <el-button type="primary" @click="detailOpen = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.audit-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
  padding: 14px 18px;
  border: 1px solid #e7eaf8;
  border-radius: 15px;
  background:
    radial-gradient(circle at 90% 10%, rgba(99, 102, 241, 0.06), transparent 30%),
    linear-gradient(135deg, #fbfcff, #f8faff);
}

.audit-banner__left {
  display: flex;
  align-items: center;
  gap: 11px;
}

.audit-shield {
  display: grid;
  flex: 0 0 auto;
  width: 34px;
  height: 34px;
  border-radius: 9px;
  color: #6366f1;
  background: #eef2ff;
  place-items: center;
}

.audit-shield svg {
  width: 18px;
  height: 18px;
}

.audit-banner strong {
  display: block;
  color: #334155;
  font-size: 11.5px;
  font-weight: 650;
}

.audit-banner p {
  margin-top: 2px;
  color: #94a3b8;
  font-size: 9.5px;
}

.audit-banner__chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.audit-banner__chips span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px 8px;
  border: 1px solid #e9edf7;
  border-radius: 6px;
  color: #7b8aa1;
  background: rgba(255, 255, 255, 0.7);
  font-size: 8.5px;
  white-space: nowrap;
}

.audit-banner__chips i {
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: #34d399;
}

.log-search {
  max-width: 300px;
}

.filter-select {
  width: 112px;
}

.date-filter {
  width: 232px !important;
}

.log-table-card {
  overflow: hidden;
}

.log-time strong {
  display: block;
  color: #536278;
  font-size: 9.5px;
  font-weight: 500;
}

.log-time span {
  display: block;
  margin-top: 1px;
  color: #aab4c3;
  font-family: "SFMono-Regular", Consolas, monospace;
  font-size: 8px;
}

.log-user {
  display: flex;
  align-items: center;
  gap: 7px;
}

.log-user strong {
  display: block;
  color: #334155;
  font-size: 9.5px;
  font-weight: 600;
}

.log-user span {
  display: block;
  color: #aab4c3;
  font-family: "SFMono-Regular", Consolas, monospace;
  font-size: 7.5px;
}

.module-badge {
  display: inline-flex;
  padding: 2px 6px;
  border-radius: 5px;
  font-size: 8.5px;
  font-weight: 600;
  white-space: nowrap;
}

.module-badge--amber {
  color: #b45309;
  background: #fffbeb;
}

.module-badge--indigo {
  color: #4f46e5;
  background: #eef2ff;
}

.module-badge--cyan {
  color: #0e7490;
  background: #ecfeff;
}

.module-badge--green {
  color: #047857;
  background: #ecfdf5;
}

.module-badge--violet {
  color: #7e22ce;
  background: #faf5ff;
}

.module-badge--slate {
  color: #64748b;
  background: #f1f5f9;
}

.action-text {
  color: #475569;
  font-size: 9.5px;
  font-weight: 550;
}

.request-cell {
  display: flex;
  align-items: center;
  min-width: 0;
  gap: 6px;
}

.method-badge {
  flex: 0 0 auto;
  padding: 1px 5px;
  border-radius: 3px;
  font-family: "SFMono-Regular", Consolas, monospace;
  font-size: 7px;
  font-weight: 700;
  letter-spacing: 0.02em;
}

.method-badge--get {
  color: #2563eb;
  background: #eff6ff;
}

.method-badge--post {
  color: #047857;
  background: #ecfdf5;
}

.method-badge--put {
  color: #b45309;
  background: #fffbeb;
}

.method-badge--delete {
  color: #b91c1c;
  background: #fef2f2;
}

.request-uri {
  overflow: hidden;
  color: #7b8aa1;
  font-family: "SFMono-Regular", Consolas, monospace;
  font-size: 8px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.duration {
  font-family: "SFMono-Regular", Consolas, monospace;
  font-size: 8.5px;
}

.duration--fast {
  color: #059669;
}

.duration--medium {
  color: #64748b;
}

.duration--slow {
  color: #d97706;
}

.result-badge {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: #047857;
  font-size: 8.5px;
  font-weight: 550;
  white-space: nowrap;
}

.result-badge i {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #10b981;
  box-shadow: 0 0 0 2px #ecfdf5;
}

.result-badge.is-failed {
  color: #b91c1c;
}

.result-badge.is-failed i {
  background: #ef4444;
  box-shadow: 0 0 0 2px #fef2f2;
}

.detail-button {
  padding: 3px 7px;
  border: 1px solid #edf1f7;
  border-radius: 5px;
  color: #7b8aa1;
  background: #fff;
  font-size: 8.5px;
  cursor: pointer;
}

.detail-button:hover {
  border-color: #c7d2fe;
  color: var(--tf-primary);
  background: #f8faff;
}

.log-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 18px 2px;
  border-top: 1px solid #f1f4f9;
}

.log-footer__hint {
  color: #b0bac8;
  font-size: 8.5px;
}

.log-footer :deep(.el-pagination) {
  padding: 13px 4px;
}

/* Detail */
.log-detail {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.detail-summary {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 13px;
  border: 1px solid #d1fae5;
  border-radius: 11px;
  background: #f0fdf9;
}

.detail-summary.is-failed {
  border-color: #fecaca;
  background: #fff8f8;
}

.summary-icon {
  display: grid;
  width: 33px;
  height: 33px;
  border-radius: 8px;
  color: #047857;
  background: #ecfdf5;
  place-items: center;
}

.detail-summary.is-failed .summary-icon {
  color: #b91c1c;
  background: #fef2f2;
}

.summary-icon svg {
  width: 19px;
  height: 19px;
}

.detail-summary strong {
  display: block;
  color: #334155;
  font-size: 11px;
  font-weight: 650;
}

.detail-summary p {
  margin-top: 1px;
  color: #8491a5;
  font-size: 8.5px;
}

.summary-duration {
  margin-left: auto;
  color: #8491a5;
  font-family: "SFMono-Regular", Consolas, monospace;
  font-size: 9px;
}

.detail-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 1px;
  overflow: hidden;
  border: 1px solid #edf1f7;
  border-radius: 10px;
  background: #edf1f7;
}

.detail-grid > div {
  padding: 9px 11px;
  background: #fff;
}

.detail-grid span {
  display: block;
  margin-bottom: 2px;
  color: #9aa6b8;
  font-size: 8.5px;
}

.detail-grid strong {
  display: block;
  overflow: hidden;
  color: #475569;
  font-size: 10px;
  font-weight: 500;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.detail-grid__full {
  grid-column: 1 / -1;
}

.detail-grid strong.detail-ua {
  overflow: hidden;
  font-size: 8px;
  text-overflow: ellipsis;
}

.detail-error {
  padding: 10px 12px;
  border: 1px solid #fee2e2;
  border-radius: 9px;
  background: #fff8f8;
}

.detail-error strong {
  color: #b91c1c;
  font-size: 9px;
}

.detail-error p {
  margin-top: 2px;
  color: #b45454;
  font-size: 9px;
  line-height: 1.55;
}

.detail-params {
  overflow: hidden;
  border: 1px solid #edf1f7;
  border-radius: 10px;
}

.detail-params__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 11px;
  border-bottom: 1px solid #edf1f7;
  color: #8491a5;
  background: #fafbfd;
  font-size: 8.5px;
}

.detail-params__head button {
  border: none;
  color: #6366f1;
  background: transparent;
  font-size: 8.5px;
  cursor: pointer;
}

.detail-params pre {
  max-height: 180px;
  padding: 11px 13px;
  margin: 0;
  overflow: auto;
  color: #64748b;
  background: #fff;
  font-family: "SFMono-Regular", Consolas, monospace;
  font-size: 9px;
  line-height: 1.6;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.mobile-log-list {
  display: none;
}

@media (max-width: 1100px) {
  .audit-banner__chips span:nth-child(2),
  .audit-banner__chips span:nth-child(3) {
    display: none;
  }

  .date-filter {
    width: 210px !important;
  }
}

@media (max-width: 900px) {
  .audit-banner {
    align-items: flex-start;
    flex-direction: column;
  }

  .audit-banner__chips {
    display: none;
  }

  .filter-select {
    flex: 1;
    width: auto;
  }

  .date-filter {
    flex: 1 1 100%;
    width: 100% !important;
  }

  .log-footer {
    flex-direction: column;
    align-items: flex-end;
    padding: 7px 10px;
  }

  .log-footer__hint {
    display: none;
  }
}

@media (max-width: 760px) {
  .log-table-card {
    display: none;
  }

  .mobile-log-list {
    display: flex;
    flex-direction: column;
    gap: 8px;
  }

  .mobile-log-card {
    padding: 12px 13px;
    border: 1px solid var(--tf-border);
    border-radius: 12px;
    background: #fff;
  }

  .mobile-log-top {
    display: flex;
    align-items: center;
    gap: 6px;
  }

  .mobile-log-top .result-badge {
    margin-left: auto;
  }

  .mobile-log-meta {
    display: flex;
    align-items: center;
    gap: 8px;
    margin-top: 8px;
    color: #9aa6b8;
    font-size: 8px;
  }

  .mobile-log-card > p {
    padding-top: 7px;
    margin-top: 7px;
    border-top: 1px dashed #f0f3f8;
    overflow: hidden;
    color: #8491a5;
    font-family: "SFMono-Regular", Consolas, monospace;
    font-size: 8px;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .mobile-pagination {
    display: flex;
    justify-content: center;
    padding: 5px 0;
  }

  .detail-grid {
    grid-template-columns: 1fr;
  }

  .detail-grid__full {
    grid-column: auto;
  }
}
</style>
