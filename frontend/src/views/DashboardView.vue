<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowRight, Plus, Refresh } from '@element-plus/icons-vue'
import type { EChartsOption } from 'echarts'
import ChartPanel from '@/components/ChartPanel.vue'
import EmptyState from '@/components/EmptyState.vue'
import PageHeader from '@/components/PageHeader.vue'
import PriorityTag from '@/components/PriorityTag.vue'
import StatusTag from '@/components/StatusTag.vue'
import UserAvatar from '@/components/UserAvatar.vue'
import { getDashboard } from '@/api/platform'
import { useAuthStore } from '@/stores/auth'
import { TASK_STATUS_META } from '@/utils/constants'
import { dueLabel, formatDateTime, fromNow, greeting, todayLongLabel } from '@/utils/date'
import type { DashboardData } from '@/types'

const router = useRouter()
const auth = useAuthStore()
const data = ref<DashboardData | null>(null)
const loading = ref(true)
const refreshing = ref(false)
const failed = ref(false)

const overview = computed(() => data.value?.overview)
const total = computed(() => overview.value?.totalTasks || 0)
const completionRate = computed(() => overview.value?.completionRate || 0)
const reviewCount = computed(
  () => data.value?.statusDistribution.find((item) => item.code === 'IN_REVIEW')?.value || 0,
)
const createdInPeriod = computed(
  () => data.value?.trend.reduce((sum, item) => sum + item.created, 0) || 0,
)
const activeRate = computed(() => (total.value ? Math.round(((overview.value?.inProgressTasks || 0) / total.value) * 100) : 0))
const pendingCount = computed(
  () =>
    data.value?.statusDistribution
      .filter((item) => ['TODO', 'IN_PROGRESS', 'IN_REVIEW'].includes(item.code))
      .reduce((sum, item) => sum + item.value, 0) || 0,
)
const trendAxisMax = computed(() => {
  const peak = Math.max(
    1,
    ...(data.value?.trend.flatMap((item) => [item.created, item.completed]) || [1]),
  )
  return Math.max(4, Math.ceil(peak * 1.25))
})

const greetingText = computed(() => `${greeting()}，${auth.displayName}`)
const subtitle = computed(
  () => `${todayLongLabel()} · 这是团队今天的协作全景，愿你从最重要的一件事开始。`,
)

const trendOption = computed<EChartsOption>(() => ({
  color: ['#6366f1', '#10b981'],
  grid: { left: 10, right: 16, top: 26, bottom: 4, containLabel: true },
  tooltip: {
    trigger: 'axis',
    backgroundColor: 'rgba(15, 23, 42, 0.92)',
    borderWidth: 0,
    padding: [9, 12],
    textStyle: { color: '#e2e8f0', fontSize: 11 },
    axisPointer: { type: 'line', lineStyle: { color: '#c7d2fe', type: 'dashed' } },
  },
  legend: {
    top: 0,
    right: 4,
    icon: 'circle',
    itemWidth: 7,
    itemHeight: 7,
    itemGap: 18,
    textStyle: { color: '#64748b', fontSize: 10.5 },
  },
  xAxis: {
    type: 'category',
    boundaryGap: false,
    data: data.value?.trend.map((item) => item.label) || [],
    axisLine: { lineStyle: { color: '#edf1f7' } },
    axisTick: { show: false },
    axisLabel: { color: '#94a3b8', fontSize: 9.5, margin: 13, interval: 1 },
  },
  yAxis: {
    type: 'value',
    minInterval: 1,
    max: trendAxisMax.value,
    splitNumber: 4,
    axisLabel: { color: '#a5b0c0', fontSize: 9 },
    splitLine: { lineStyle: { color: '#f0f3f9', type: 'dashed' } },
  },
  series: [
    {
      name: '新增任务',
      type: 'line',
      smooth: false,
      symbol: 'circle',
      symbolSize: 4,
      showSymbol: true,
      data: data.value?.trend.map((item) => item.created) || [],
      lineStyle: { width: 2.2, color: '#6366f1' },
      itemStyle: { color: '#6366f1', borderColor: '#fff', borderWidth: 2 },
      areaStyle: {
        color: {
          type: 'linear',
          x: 0,
          y: 0,
          x2: 0,
          y2: 1,
          colorStops: [
            { offset: 0, color: 'rgba(99, 102, 241, 0.16)' },
            { offset: 1, color: 'rgba(99, 102, 241, 0)' },
          ],
        },
      },
    },
    {
      name: '完成任务',
      type: 'line',
      smooth: false,
      symbol: 'circle',
      symbolSize: 4,
      showSymbol: true,
      data: data.value?.trend.map((item) => item.completed) || [],
      lineStyle: { width: 2, color: '#10b981' },
      itemStyle: { color: '#10b981', borderColor: '#fff', borderWidth: 2 },
      areaStyle: {
        color: {
          type: 'linear',
          x: 0,
          y: 0,
          x2: 0,
          y2: 1,
          colorStops: [
            { offset: 0, color: 'rgba(16, 185, 129, 0.1)' },
            { offset: 1, color: 'rgba(16, 185, 129, 0)' },
          ],
        },
      },
    },
  ],
}))

const statusOption = computed<EChartsOption>(() => ({
  title: {
    text: String(total.value),
    subtext: '任务总量',
    left: 'center',
    top: '34%',
    textStyle: { color: '#0f172a', fontSize: 24, fontWeight: 700, fontFamily: 'Inter, sans-serif' },
    subtextStyle: { color: '#94a3b8', fontSize: 9.5, lineHeight: 18 },
  },
  tooltip: {
    trigger: 'item',
    backgroundColor: 'rgba(15, 23, 42, 0.92)',
    borderWidth: 0,
    textStyle: { color: '#e2e8f0', fontSize: 11 },
    formatter: '{b}<br/>{c} 个任务 · {d}%',
  },
  series: [
    {
      type: 'pie',
      radius: ['58%', '78%'],
      center: ['50%', '50%'],
      avoidLabelOverlap: true,
      padAngle: 3,
      itemStyle: { borderRadius: 8, borderColor: '#fff', borderWidth: 2 },
      label: { show: false },
      labelLine: { show: false },
      emphasis: { scale: true, scaleSize: 3 },
      data:
        data.value?.statusDistribution.map((item) => ({
          name: item.label,
          value: item.value,
          itemStyle: { color: TASK_STATUS_META[item.code as keyof typeof TASK_STATUS_META]?.color || '#94a3b8' },
        })) || [],
    },
  ],
}))

onMounted(() => {
  void load()
})

async function load(isRefresh = false) {
  if (isRefresh) refreshing.value = true
  else loading.value = true
  failed.value = false
  try {
    data.value = await getDashboard(isRefresh)
    if (isRefresh) ElMessage.success('看板数据已刷新')
  } catch {
    failed.value = true
  } finally {
    loading.value = false
    refreshing.value = false
  }
}

function openTask(id: number) {
  router.push({ path: '/tasks', query: { task: String(id) } })
}

function goTasks() {
  router.push('/tasks')
}

function goCreate() {
  router.push({ path: '/tasks', query: { create: '1' } })
}

function statusPercent(value: number): number {
  return total.value ? Math.round((value / total.value) * 100) : 0
}

function workloadWidth(value: number): number {
  const max = Math.max(...(data.value?.workload.map((item) => item.total) || [1]), 1)
  return Math.max(value > 0 ? 5 : 0, Math.round((value / max) * 100))
}

function maxTeamTotal(): number {
  return Math.max(...(data.value?.workload.map((item) => item.total) || [1]), 1)
}
</script>

<template>
  <div class="tf-page dashboard-page">
    <PageHeader
      kicker="Workspace overview"
      :title="greetingText"
      :description="subtitle"
    >
      <template #actions>
        <el-button :loading="refreshing" plain class="refresh-button" @click="load(true)">
          <el-icon v-if="!refreshing"><Refresh /></el-icon>
          刷新数据
        </el-button>
        <el-button v-if="auth.hasPermission('TASK_CREATE')" type="primary" @click="goCreate">
          <el-icon><Plus /></el-icon>
          新建任务
        </el-button>
      </template>
    </PageHeader>

    <div v-if="loading" class="dashboard-skeleton">
      <div class="skeleton-cards">
        <div v-for="i in 4" :key="i" class="skeleton-card">
          <span class="sk-line sk-line--sm" />
          <span class="sk-line sk-line--lg" />
          <span class="sk-line sk-line--md" />
        </div>
      </div>
      <div class="skeleton-panels">
        <div class="skeleton-panel" />
        <div class="skeleton-panel" />
      </div>
    </div>

    <EmptyState
      v-else-if="failed || !data"
      title="看板数据暂时无法加载"
      description="请检查后端服务与数据库连接后重试。"
    >
      <el-button type="primary" @click="load()">重新加载</el-button>
    </EmptyState>

    <template v-else>
      <section class="metric-grid">
        <article class="metric-card metric-card--indigo animate-rise">
          <div class="metric-top">
            <span class="metric-icon">
              <svg viewBox="0 0 24 24" fill="none"><rect x="4" y="4" width="16" height="16" rx="3" stroke="currentColor" stroke-width="1.6"/><path d="M8 9h8M8 13h5M8 17h3" stroke="currentColor" stroke-width="1.5" stroke-linecap="round"/></svg>
            </span>
            <span class="metric-chip"><i class="up" /> +{{ createdInPeriod }} / 14d</span>
          </div>
          <div class="metric-label">任务总量</div>
          <div class="metric-value">{{ overview?.totalTasks || 0 }}</div>
          <div class="metric-foot">
            <span>覆盖 {{ overview?.teamMembers || 0 }} 位团队成员</span>
            <span class="metric-mini-bars" aria-hidden="true">
              <i v-for="n in 6" :key="n" :style="{ height: `${25 + ((n * 13) % 60)}%` }" />
            </span>
          </div>
        </article>

        <article class="metric-card metric-card--cyan animate-rise">
          <div class="metric-top">
            <span class="metric-icon">
              <svg viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="8.5" stroke="currentColor" stroke-width="1.6"/><path d="M12 7.5V12l3 2" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"/></svg>
            </span>
            <span class="metric-chip"><i class="pulse" /> LIVE</span>
          </div>
          <div class="metric-label">进行中</div>
          <div class="metric-value">{{ overview?.inProgressTasks || 0 }}</div>
          <div class="metric-foot">
            <span>占全部任务 {{ activeRate }}%</span>
            <span class="metric-soft">{{ reviewCount }} 项待验收</span>
          </div>
        </article>

        <article class="metric-card metric-card--green animate-rise">
          <div class="metric-top">
            <span class="metric-icon">
              <svg viewBox="0 0 24 24" fill="none"><path d="M4 17.5V9.5M10 17.5V5.5M16 17.5v-5M22 17.5H2" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"/></svg>
            </span>
            <span class="metric-chip metric-chip--green">目标 80%</span>
          </div>
          <div class="metric-label">任务完成率</div>
          <div class="metric-value">{{ completionRate }}<small>%</small></div>
          <div class="metric-foot metric-foot--progress">
            <span>{{ overview?.completedTasks || 0 }} 项已完成</span>
            <span class="metric-progress"><i :style="{ width: `${completionRate}%` }" /></span>
          </div>
        </article>

        <article class="metric-card metric-card--red animate-rise">
          <div class="metric-top">
            <span class="metric-icon">
              <svg viewBox="0 0 24 24" fill="none"><path d="M12 3.5l9 16H3l9-16z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"/><path d="M12 9v4.5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round"/><circle cx="12" cy="16.6" r="0.9" fill="currentColor"/></svg>
            </span>
            <span class="metric-chip metric-chip--red">{{ overview?.overdueTasks ? '需要关注' : '状态良好' }}</span>
          </div>
          <div class="metric-label">逾期任务</div>
          <div class="metric-value">{{ overview?.overdueTasks || 0 }}</div>
          <div class="metric-foot">
            <span>{{ overview?.overdueTasks ? '建议今天优先处理' : '当前没有逾期任务' }}</span>
            <span class="metric-soft">健康度</span>
          </div>
        </article>
      </section>

      <section class="main-charts">
        <article class="surface-card trend-card">
          <div class="card-head">
            <div>
              <h3 class="card-title">任务趋势</h3>
              <p class="card-caption">最近 14 天新增与完成任务对比</p>
            </div>
            <span class="card-stat"><strong>{{ createdInPeriod }}</strong> 项新增</span>
          </div>
          <div class="trend-body">
            <ChartPanel :option="trendOption" height="292px" />
          </div>
        </article>

        <article class="surface-card status-card">
          <div class="card-head">
            <div>
              <h3 class="card-title">任务状态分布</h3>
              <p class="card-caption">当前工作流的健康结构</p>
            </div>
            <button class="link-button" @click="goTasks">
              全部任务
              <el-icon><ArrowRight /></el-icon>
            </button>
          </div>
          <div class="status-chart-block">
            <ChartPanel v-if="total" :option="statusOption" height="215px" />
            <div v-else class="chart-empty">暂无任务数据</div>
            <div class="status-legend">
              <div
                v-for="item in data.statusDistribution"
                :key="item.code"
                class="status-legend__row"
              >
                <span
                  class="legend-dot"
                  :style="{ background: TASK_STATUS_META[item.code as keyof typeof TASK_STATUS_META]?.color }"
                />
                <span class="legend-name">{{ item.label }}</span>
                <span class="legend-bar">
                  <i
                    :style="{
                      width: `${statusPercent(item.value)}%`,
                      background: TASK_STATUS_META[item.code as keyof typeof TASK_STATUS_META]?.color,
                    }"
                  />
                </span>
                <strong>{{ item.value }}</strong>
              </div>
            </div>
          </div>
        </article>
      </section>

      <section class="secondary-grid">
        <article class="surface-card workload-card">
          <div class="card-head">
            <div>
              <h3 class="card-title">团队任务负载</h3>
              <p class="card-caption">按负责人统计，关注过载与闲置</p>
            </div>
            <span class="legend-inline">
              <i class="done" />已完成
              <i class="pending" />待处理
            </span>
          </div>
          <div v-if="data.workload.length" class="workload-list">
            <div v-for="member in data.workload" :key="member.userId" class="workload-row">
              <UserAvatar :name="member.name" :avatar="member.avatar" :seed="member.userId" :size="32" />
              <div class="workload-person">
                <strong>{{ member.name }}</strong>
                <span>{{ member.completed }} / {{ member.total }} 项完成</span>
              </div>
              <div class="workload-track">
                <div class="workload-bar">
                  <span
                    class="workload-bar__done"
                    :style="{ width: `${(member.completed / maxTeamTotal()) * 100}%` }"
                  />
                  <span
                    class="workload-bar__pending"
                    :style="{ width: `${(member.pending / maxTeamTotal()) * 100}%` }"
                  />
                </div>
                <div class="workload-scale">
                  <span>{{ member.total }} 项任务</span>
                  <span>{{ member.total ? Math.round((member.completed / member.total) * 100) : 0 }}%</span>
                </div>
              </div>
            </div>
          </div>
          <EmptyState v-else compact title="暂无负载数据" description="创建任务并分配负责人后，这里会自动形成负载视图。" />
        </article>

        <article class="surface-card my-tasks-card">
          <div class="card-head">
            <div>
              <h3 class="card-title">我的待办</h3>
              <p class="card-caption">优先处理最接近截止时间的任务</p>
            </div>
            <span class="count-pill">{{ data.myTasks.length }}</span>
          </div>
          <div v-if="data.myTasks.length" class="my-task-list">
            <button
              v-for="task in data.myTasks"
              :key="task.id"
              class="my-task-item"
              @click="openTask(task.id)"
            >
              <span class="my-task-status" :style="{ background: TASK_STATUS_META[task.status].color }" />
              <div class="my-task-copy">
                <strong>{{ task.title }}</strong>
                <div>
                  <span :class="{ 'is-overdue': task.overdue }">{{ dueLabel(task.dueDate, task.overdue) }}</span>
                  <span>·</span>
                  <span>{{ task.taskNo }}</span>
                </div>
              </div>
              <StatusTag :status="task.status" :label="task.statusLabel" size="small" />
            </button>
            <button class="view-all-tasks" @click="goTasks">
              查看全部任务
              <el-icon><ArrowRight /></el-icon>
            </button>
          </div>
          <EmptyState
            v-else
            compact
            title="没有待处理任务"
            description="今天可以专注于推进长期目标，或创建新的协作任务。"
          >
            <el-button v-if="auth.hasPermission('TASK_CREATE')" size="small" type="primary" @click="goCreate">创建任务</el-button>
          </EmptyState>
        </article>
      </section>

      <section class="surface-card recent-card">
        <div class="card-head">
          <div>
            <h3 class="card-title">最近更新</h3>
            <p class="card-caption">跨团队的最新协作进展</p>
          </div>
          <span class="updated-at">
            <i />
            更新于 {{ formatDateTime(data.generatedAt, 'HH:mm:ss') }}
          </span>
        </div>
        <div v-if="data.recentTasks.length" class="recent-list">
          <button
            v-for="task in data.recentTasks"
            :key="task.id"
            class="recent-row"
            @click="openTask(task.id)"
          >
            <span class="recent-mark" :style="{ color: TASK_STATUS_META[task.status].color, background: TASK_STATUS_META[task.status].bg }">
              {{ task.title.slice(0, 1) }}
            </span>
            <div class="recent-main">
              <strong>{{ task.title }}</strong>
              <span>{{ task.taskNo }} · {{ task.creator.realName }} 创建</span>
            </div>
            <div class="recent-assignee">
              <UserAvatar v-if="task.assignee" :name="task.assignee.realName" :avatar="task.assignee.avatar" :seed="task.assignee.id" :size="24" />
              <span>{{ task.assignee?.realName || '未分配' }}</span>
            </div>
            <PriorityTag :priority="task.priority" :label="task.priorityLabel" />
            <StatusTag :status="task.status" :label="task.statusLabel" size="small" />
            <time>{{ fromNow(task.updatedAt) }}</time>
            <el-icon class="recent-arrow"><ArrowRight /></el-icon>
          </button>
        </div>
        <EmptyState v-else compact title="暂无最近更新" description="团队开始协作后，这里会展示最新进展。" />
      </section>

      <p class="dashboard-footnote">
        数据由 TaskFlow 实时聚合，Redis 缓存 45 秒 · 当前视图：
        {{ auth.hasRole('ADMIN') || auth.hasRole('MANAGER') ? '全团队' : '与我相关' }}
      </p>
    </template>
  </div>
</template>

<style scoped>
.dashboard-page {
  gap: 19px;
}

.refresh-button {
  height: 38px;
  color: #64748b;
  font-size: 11.5px;
}

/* Skeleton */
.dashboard-skeleton {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.skeleton-cards {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 14px;
}

.skeleton-card {
  height: 160px;
  padding: 20px;
  border: 1px solid var(--tf-border);
  border-radius: 18px;
  background: #fff;
}

.sk-line {
  display: block;
  height: 10px;
  margin-bottom: 15px;
  border-radius: 5px;
  background: linear-gradient(90deg, #f1f5f9 25%, #f8fafc 40%, #f1f5f9 60%);
  background-size: 200% 100%;
  animation: tf-shimmer 1.5s infinite;
}

.sk-line--sm {
  width: 28%;
}

.sk-line--lg {
  width: 48%;
  height: 29px;
  margin-top: 22px;
}

.sk-line--md {
  width: 67%;
  margin-top: 22px;
}

.skeleton-panels {
  display: grid;
  grid-template-columns: 1.7fr 1fr;
  gap: 14px;
}

.skeleton-panel {
  height: 370px;
  border: 1px solid var(--tf-border);
  border-radius: 20px;
  background: linear-gradient(90deg, #fff 25%, #f8fafc 40%, #fff 60%);
  background-size: 200% 100%;
  animation: tf-shimmer 1.5s infinite;
}

/* Metrics */
.metric-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.metric-card {
  position: relative;
  overflow: hidden;
  padding: 17px 18px 15px;
  border: 1px solid var(--tf-border);
  border-radius: 17px;
  background: #fff;
  box-shadow: var(--tf-shadow-sm);
  transition: transform 0.2s ease, box-shadow 0.2s ease;
}

.metric-card:hover {
  box-shadow: 0 16px 36px -25px rgba(15, 23, 42, 0.26);
  transform: translateY(-2px);
}

.metric-card::after {
  position: absolute;
  top: -45px;
  right: -35px;
  width: 115px;
  height: 115px;
  border-radius: 50%;
  background: radial-gradient(circle, var(--metric-soft), transparent 68%);
  content: "";
  pointer-events: none;
}

.metric-card--indigo {
  --metric-soft: rgba(99, 102, 241, 0.12);
  --metric-accent: #4f46e5;
  --metric-icon-bg: #eef2ff;
}

.metric-card--cyan {
  --metric-soft: rgba(6, 182, 212, 0.11);
  --metric-accent: #0891b2;
  --metric-icon-bg: #ecfeff;
}

.metric-card--green {
  --metric-soft: rgba(16, 185, 129, 0.11);
  --metric-accent: #059669;
  --metric-icon-bg: #ecfdf5;
}

.metric-card--red {
  --metric-soft: rgba(239, 68, 68, 0.09);
  --metric-accent: #dc2626;
  --metric-icon-bg: #fef2f2;
}

.metric-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}

.metric-icon {
  display: grid;
  width: 35px;
  height: 35px;
  border-radius: 10px;
  color: var(--metric-accent);
  background: var(--metric-icon-bg);
  place-items: center;
}

.metric-icon svg {
  width: 18px;
  height: 18px;
}

.metric-chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px 7px;
  border-radius: 5px;
  color: var(--metric-accent);
  background: var(--metric-icon-bg);
  font-size: 8px;
  font-weight: 650;
  white-space: nowrap;
}

.metric-chip i {
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: currentColor;
}

.metric-chip i.up {
  position: relative;
  width: 0;
  height: 0;
  border-right: 3px solid transparent;
  border-bottom: 4px solid currentColor;
  border-left: 3px solid transparent;
  border-radius: 0;
  background: transparent;
}

.metric-chip i.pulse {
  animation: live-pulse 1.8s ease-out infinite;
}

@keyframes live-pulse {
  0% {
    box-shadow: 0 0 0 0 rgba(8, 145, 178, 0.35);
  }
  70% {
    box-shadow: 0 0 0 5px rgba(8, 145, 178, 0);
  }
  100% {
    box-shadow: 0 0 0 0 rgba(8, 145, 178, 0);
  }
}

.metric-chip--green {
  color: #047857;
  background: #ecfdf5;
}

.metric-chip--red {
  color: #b91c1c;
  background: #fef2f2;
}

.metric-label {
  color: #7d8ba1;
  font-size: 10px;
  font-weight: 540;
}

.metric-value {
  margin: 0 0 10px;
  color: #0f172a;
  font-size: 31px;
  font-weight: 760;
  letter-spacing: -0.045em;
  line-height: 1.15;
}

.metric-value small {
  margin-left: 1px;
  color: #64748b;
  font-size: 15px;
  font-weight: 600;
}

.metric-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  color: #9aa6b8;
  font-size: 8.5px;
}

.metric-soft {
  color: var(--metric-accent);
  font-weight: 600;
}

.metric-mini-bars {
  display: inline-flex;
  align-items: flex-end;
  height: 17px;
  gap: 2px;
}

.metric-mini-bars i {
  width: 3px;
  border-radius: 2px;
  background: linear-gradient(#818cf8, #c7d2fe);
  opacity: 0.6;
}

.metric-foot--progress {
  gap: 11px;
}

.metric-progress {
  flex: 1;
  max-width: 80px;
  height: 3px;
  overflow: hidden;
  border-radius: 99px;
  background: #eef2f7;
}

.metric-progress i {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #34d399, #10b981);
  transition: width 0.5s ease;
}

/* Charts */
.main-charts {
  display: grid;
  grid-template-columns: minmax(0, 1.72fr) minmax(310px, 1fr);
  gap: 14px;
}

.trend-card,
.status-card {
  min-width: 0;
}

.card-stat {
  padding: 3px 8px;
  border-radius: 5px;
  color: #64748b;
  background: #f8fafc;
  font-size: 9px;
}

.card-stat strong {
  color: #4f46e5;
  font-size: 11px;
  font-weight: 700;
}

.trend-body {
  padding: 0 13px 8px 8px;
}

.link-button {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  padding: 0;
  border: none;
  color: #7b8aa1;
  background: none;
  font-size: 9.5px;
  cursor: pointer;
  transition: color 0.15s ease;
}

.link-button:hover {
  color: var(--tf-primary);
}

.link-button .el-icon {
  font-size: 11px;
}

.status-chart-block {
  padding: 0 18px 14px;
}

.chart-empty {
  display: grid;
  height: 215px;
  color: #9aa6b8;
  font-size: 11px;
  place-items: center;
}

.status-legend {
  display: flex;
  flex-direction: column;
  gap: 7px;
  padding: 0 2px;
}

.status-legend__row {
  display: flex;
  align-items: center;
  gap: 7px;
}

.legend-dot {
  flex: 0 0 auto;
  width: 5px;
  height: 5px;
  border-radius: 50%;
}

.legend-name {
  width: 42px;
  color: #7b8aa1;
  font-size: 9px;
}

.legend-bar {
  flex: 1;
  height: 3px;
  overflow: hidden;
  border-radius: 99px;
  background: #f1f5f9;
}

.legend-bar i {
  display: block;
  height: 100%;
  border-radius: inherit;
  transition: width 0.4s ease;
}

.status-legend__row strong {
  width: 19px;
  color: #475569;
  font-size: 9px;
  font-weight: 650;
  text-align: right;
}

/* Secondary */
.secondary-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.25fr) minmax(340px, 1fr);
  gap: 14px;
}

.legend-inline {
  display: flex;
  align-items: center;
  gap: 5px;
  color: #94a3b8;
  font-size: 8.5px;
  white-space: nowrap;
}

.legend-inline i {
  width: 5px;
  height: 5px;
  margin-left: 5px;
  border-radius: 2px;
}

.legend-inline i:first-child {
  margin-left: 0;
}

.legend-inline i.done {
  background: #34d399;
}

.legend-inline i.pending {
  background: #c7d2fe;
}

.workload-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 17px 22px 20px;
}

.workload-row {
  display: flex;
  align-items: center;
  gap: 9px;
}

.workload-person {
  display: flex;
  flex: 0 0 86px;
  min-width: 0;
  flex-direction: column;
}

.workload-person strong {
  overflow: hidden;
  color: #334155;
  font-size: 10.5px;
  font-weight: 620;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.workload-person span {
  color: #9aa6b8;
  font-size: 8px;
}

.workload-track {
  flex: 1;
  min-width: 0;
}

.workload-bar {
  display: flex;
  height: 7px;
  overflow: hidden;
  border-radius: 99px;
  background: #f4f6fa;
}

.workload-bar__done {
  height: 100%;
  border-radius: 99px 0 0 99px;
  background: linear-gradient(90deg, #34d399, #10b981);
  transition: width 0.5s ease;
}

.workload-bar__pending {
  height: 100%;
  border-radius: 0 99px 99px 0;
  background: linear-gradient(90deg, #c7d2fe, #e0e7ff);
  transition: width 0.5s ease;
}

.workload-scale {
  display: flex;
  justify-content: space-between;
  margin-top: 3px;
  color: #aab4c3;
  font-size: 7.5px;
}

.count-pill {
  display: inline-grid;
  min-width: 22px;
  height: 22px;
  padding: 0 6px;
  border-radius: 6px;
  color: #4f46e5;
  background: #eef2ff;
  font-size: 10px;
  font-weight: 700;
  place-items: center;
}

.my-task-list {
  padding: 12px 14px 14px;
}

.my-task-item {
  display: flex;
  align-items: center;
  width: 100%;
  gap: 9px;
  padding: 9px 8px;
  border: none;
  border-radius: 9px;
  background: transparent;
  text-align: left;
  cursor: pointer;
  transition: background 0.15s ease;
}

.my-task-item:hover {
  background: #fafbff;
}

.my-task-status {
  flex: 0 0 auto;
  width: 5px;
  height: 28px;
  border-radius: 99px;
  opacity: 0.85;
}

.my-task-copy {
  flex: 1;
  min-width: 0;
}

.my-task-copy strong {
  display: block;
  overflow: hidden;
  color: #334155;
  font-size: 10.5px;
  font-weight: 580;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.my-task-copy div {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 3px;
  color: #a5b0c0;
  font-size: 8px;
}

.my-task-copy .is-overdue {
  color: #dc2626;
}

.my-task-copy span:last-child {
  font-family: "SFMono-Regular", Consolas, monospace;
  font-size: 7.5px;
}

.view-all-tasks {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  gap: 4px;
  height: 30px;
  margin-top: 3px;
  border: none;
  border-top: 1px dashed #edf1f7;
  color: #8b98ac;
  background: none;
  font-size: 8.5px;
  cursor: pointer;
}

.view-all-tasks:hover {
  color: var(--tf-primary);
}

/* Recent */
.recent-list {
  padding: 13px 20px 17px;
}

.recent-row {
  display: grid;
  align-items: center;
  width: 100%;
  grid-template-columns: 34px minmax(190px, 1.7fr) minmax(100px, 0.8fr) 62px 80px 55px 16px;
  gap: 12px;
  padding: 9px 8px;
  border: none;
  border-radius: 9px;
  background: transparent;
  text-align: left;
  cursor: pointer;
  transition: background 0.15s ease;
}

.recent-row:hover {
  background: #fafbff;
}

.recent-mark {
  display: grid;
  width: 30px;
  height: 30px;
  border-radius: 8px;
  font-size: 10.5px;
  font-weight: 700;
  place-items: center;
}

.recent-main {
  min-width: 0;
}

.recent-main strong {
  display: block;
  overflow: hidden;
  color: #334155;
  font-size: 10.5px;
  font-weight: 590;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.recent-main span {
  color: #a0acbd;
  font-size: 8px;
}

.recent-assignee {
  display: flex;
  align-items: center;
  min-width: 0;
  gap: 5px;
  color: #7b8aa1;
  font-size: 9px;
}

.recent-assignee span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.recent-row time {
  color: #aab4c3;
  font-size: 8px;
  text-align: right;
  white-space: nowrap;
}

.recent-arrow {
  color: #cbd5e1;
  font-size: 12px;
  transition: transform 0.15s ease;
}

.recent-row:hover .recent-arrow {
  color: #818cf8;
  transform: translateX(2px);
}

.updated-at {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: #9aa6b8;
  font-size: 8.5px;
}

.updated-at i {
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: #34d399;
}

.dashboard-footnote {
  color: #b0bac8;
  font-size: 8.5px;
  text-align: center;
}

@media (max-width: 1250px) {
  .metric-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .skeleton-cards {
    grid-template-columns: repeat(2, 1fr);
  }

  .main-charts {
    grid-template-columns: 1.5fr 1fr;
  }

  .secondary-grid {
    grid-template-columns: 1fr;
  }

  .recent-row {
    grid-template-columns: 34px minmax(160px, 1.7fr) minmax(90px, 0.8fr) 60px 80px 16px;
  }

  .recent-row time {
    display: none;
  }
}

@media (max-width: 900px) {
  .main-charts {
    grid-template-columns: 1fr;
  }

  .skeleton-panels {
    grid-template-columns: 1fr;
  }

  .metric-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .recent-row {
    grid-template-columns: 34px minmax(0, 1fr) 72px 60px;
  }

  .recent-assignee,
  .recent-row time,
  .recent-row > :deep(.priority-tag),
  .recent-arrow {
    display: none;
  }
}

@media (max-width: 560px) {
  .metric-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 9px;
  }

  .skeleton-cards {
    grid-template-columns: 1fr;
  }

  .metric-card {
    padding: 14px;
    border-radius: 14px;
  }

  .metric-value {
    font-size: 26px;
  }

  .metric-chip {
    display: none;
  }

  .metric-top {
    margin-bottom: 11px;
  }

  .metric-foot {
    font-size: 7.5px;
  }

  .metric-mini-bars {
    display: none;
  }

  .workload-list {
    padding: 15px 16px 18px;
  }

  .workload-person {
    flex-basis: 65px;
  }

  .status-legend__row strong {
    width: 16px;
  }

  .recent-row {
    grid-template-columns: 30px minmax(0, 1fr) 62px;
    gap: 8px;
  }

  .recent-row > :deep(.status-tag) {
    display: none;
  }

  .recent-list {
    padding: 10px 12px 14px;
  }

  .recent-main strong {
    font-size: 10px;
  }
}
</style>
