<script setup lang="ts">
import { computed, markRaw, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  ArrowDown,
  Calendar,
  DataAnalysis,
  Document,
  Expand,
  Fold,
  FolderOpened,
  List,
  SwitchButton,
  UserFilled,
} from '@element-plus/icons-vue'
import BrandMark from '@/components/BrandMark.vue'
import UserAvatar from '@/components/UserAvatar.vue'
import { useAppStore } from '@/stores/app'
import { useAuthStore } from '@/stores/auth'
import { todayLongLabel } from '@/utils/date'
import { ROLE_META } from '@/utils/constants'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const appStore = useAppStore()
const profileOpen = ref(false)

interface NavItem {
  name: string
  path: string
  label: string
  permission: string
  icon: object
  badge?: string
}

const navGroups: { label: string; items: NavItem[] }[] = [
  {
    label: '工作台',
    items: [
      {
        name: 'dashboard',
        path: '/dashboard',
        label: '数据看板',
        permission: 'DASHBOARD_VIEW',
        icon: markRaw(DataAnalysis),
      },
    ],
  },
  {
    label: '协作空间',
    items: [
      {
        name: 'tasks',
        path: '/tasks',
        label: '任务中心',
        permission: 'TASK_VIEW',
        icon: markRaw(List),
      },
      {
        name: 'files',
        path: '/files',
        label: '文件中心',
        permission: 'FILE_VIEW',
        icon: markRaw(FolderOpened),
      },
    ],
  },
  {
    label: '平台管理',
    items: [
      {
        name: 'team',
        path: '/team',
        label: '团队管理',
        permission: 'USER_MANAGE',
        icon: markRaw(UserFilled),
      },
      {
        name: 'logs',
        path: '/logs',
        label: '操作日志',
        permission: 'LOG_VIEW',
        icon: markRaw(Document),
      },
    ],
  },
]

const visibleGroups = computed(() =>
  navGroups
    .map((group) => ({
      ...group,
      items: group.items.filter((item) => auth.hasPermission(item.permission)),
    }))
    .filter((group) => group.items.length > 0),
)

const pageTitle = computed(() => route.meta.title || '工作空间')
const navGroup = computed(() => route.meta.navGroup || 'TaskFlow')
const today = todayLongLabel()
const currentRoleMeta = computed(() => {
  const role = auth.user?.roles?.[0] || 'MEMBER'
  return ROLE_META[role] || ROLE_META.MEMBER
})

watch(
  () => route.fullPath,
  () => appStore.closeMobileSidebar(),
)

function closeMobile() {
  appStore.closeMobileSidebar()
}

function handleToggleSidebar() {
  if (window.innerWidth <= 1024) {
    appStore.openMobileSidebar()
  } else {
    appStore.toggleSidebar()
  }
}

async function handleCommand(command: string) {
  if (command === 'profile') {
    profileOpen.value = true
  } else if (command === 'refresh') {
    try {
      await auth.fetchMe()
      ElMessage.success('个人信息已刷新')
    } catch {
      // interceptor has already shown the reason
    }
  } else if (command === 'logout') {
    try {
      await ElMessageBox.confirm('退出后需要重新登录才能继续协作，确定退出吗？', '退出登录', {
        confirmButtonText: '退出登录',
        cancelButtonText: '继续工作',
        type: 'warning',
      })
    } catch {
      return
    }
    await auth.logout()
    ElMessage.success('已安全退出')
    await router.replace({ name: 'login' })
  }
}
</script>

<template>
  <div
    class="app-shell"
    :class="{
      'sidebar-collapsed': appStore.sidebarCollapsed,
      'mobile-sidebar-open': appStore.mobileSidebarOpen,
    }"
  >
    <aside class="sidebar">
      <div class="sidebar-glow" aria-hidden="true" />
      <router-link to="/dashboard" class="brand">
        <BrandMark :size="36" />
        <span class="brand-copy">
          <strong>TaskFlow</strong>
          <small>TEAM COLLABORATION</small>
        </span>
      </router-link>

      <div class="workspace-chip">
        <span class="workspace-chip__avatar">TF</span>
        <div class="workspace-chip__copy">
          <strong>协作工作空间</strong>
          <span><i /> 团队版 · 正常运行</span>
        </div>
        <span class="workspace-chip__dot">··</span>
      </div>

      <nav class="sidebar-nav">
        <div v-for="group in visibleGroups" :key="group.label" class="nav-group">
          <div class="nav-group__label">{{ group.label }}</div>
          <router-link
            v-for="item in group.items"
            :key="item.name"
            :to="item.path"
            class="nav-link"
            :class="{ 'is-active': route.name === item.name }"
            :title="appStore.sidebarCollapsed ? item.label : undefined"
          >
            <span class="nav-active-bar" />
            <el-icon class="nav-icon"><component :is="item.icon" /></el-icon>
            <span class="nav-label">{{ item.label }}</span>
            <span v-if="item.badge" class="nav-badge">{{ item.badge }}</span>
          </router-link>
        </div>
      </nav>

      <div class="sidebar-bottom">
        <div class="sidebar-tip">
          <div class="sidebar-tip__icon">
            <svg viewBox="0 0 24 24" fill="none" aria-hidden="true">
              <path d="M12 3v2M12 19v2M5.64 5.64l1.42 1.42M16.94 16.94l1.42 1.42M3 12h2M19 12h2M5.64 18.36l1.42-1.42M16.94 7.06l1.42-1.42" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" />
              <circle cx="12" cy="12" r="3.2" stroke="currentColor" stroke-width="1.5" />
            </svg>
          </div>
          <div>
            <strong>保持节奏</strong>
            <p>每天推进一件最重要的事，比忙碌更有价值。</p>
          </div>
        </div>
        <div class="sidebar-meta">
          <span>v1.0.0</span>
          <span>Enterprise</span>
        </div>
      </div>
    </aside>

    <div
      class="mobile-overlay"
      :class="{ 'is-visible': appStore.mobileSidebarOpen }"
      @click="closeMobile"
    />

    <div class="main-wrap">
      <header class="topbar">
        <div class="topbar-left">
          <button class="icon-button collapse-button" :title="appStore.sidebarCollapsed ? '展开侧边栏' : '收起侧边栏'" @click="handleToggleSidebar">
            <el-icon :size="18">
              <Expand v-if="appStore.sidebarCollapsed" />
              <Fold v-else />
            </el-icon>
          </button>
          <div class="breadcrumb">
            <span class="breadcrumb__group">{{ navGroup }}</span>
            <span class="breadcrumb__slash">/</span>
            <strong>{{ pageTitle }}</strong>
          </div>
        </div>

        <div class="topbar-right">
          <div class="topbar-date">
            <el-icon :size="14"><Calendar /></el-icon>
            <span>{{ today }}</span>
          </div>

          <el-dropdown trigger="click" @command="handleCommand">
            <button class="user-trigger">
              <UserAvatar :name="auth.user?.realName" :avatar="auth.user?.avatar" :seed="auth.user?.id" :size="34" />
              <span class="user-trigger__copy">
                <strong>{{ auth.displayName }}</strong>
                <small>{{ auth.primaryRole }}</small>
              </span>
              <el-icon class="user-trigger__arrow" :size="13"><ArrowDown /></el-icon>
            </button>
            <template #dropdown>
              <el-dropdown-menu class="user-dropdown">
                <div class="dropdown-profile">
                  <UserAvatar :name="auth.user?.realName" :avatar="auth.user?.avatar" :seed="auth.user?.id" :size="38" />
                  <div>
                    <strong>{{ auth.displayName }}</strong>
                    <span>{{ auth.user?.username }} · {{ auth.user?.department || 'TaskFlow' }}</span>
                  </div>
                </div>
                <el-dropdown-item command="profile">
                  <el-icon><UserFilled /></el-icon>
                  个人资料
                </el-dropdown-item>
                <el-dropdown-item command="refresh">
                  <el-icon><DataAnalysis /></el-icon>
                  刷新账号信息
                </el-dropdown-item>
                <el-dropdown-item command="logout" divided>
                  <el-icon><SwitchButton /></el-icon>
                  退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="content">
        <router-view v-slot="{ Component }">
          <transition name="page" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </main>
    </div>

    <el-dialog v-model="profileOpen" width="510px" title="个人资料" align-center>
      <div v-if="auth.user" class="profile-card">
        <div class="profile-banner">
          <div class="profile-banner__pattern" />
          <UserAvatar :name="auth.user.realName" :avatar="auth.user.avatar" :seed="auth.user.id" :size="66" />
          <div class="profile-banner__copy">
            <h3>{{ auth.user.realName }}</h3>
            <p>{{ auth.user.jobTitle || '团队成员' }} · {{ auth.user.department || 'TaskFlow' }}</p>
          </div>
          <span class="profile-role" :style="{ color: currentRoleMeta.color, background: currentRoleMeta.bg }">
            {{ auth.user.roleNames?.join(' / ') }}
          </span>
        </div>
        <div class="profile-info-grid">
          <div>
            <span>登录账号</span>
            <strong>{{ auth.user.username }}</strong>
          </div>
          <div>
            <span>企业邮箱</span>
            <strong>{{ auth.user.email || '未设置' }}</strong>
          </div>
          <div>
            <span>所属部门</span>
            <strong>{{ auth.user.department || '未设置' }}</strong>
          </div>
          <div>
            <span>最近登录</span>
            <strong>{{ auth.user.lastLoginAt ? new Date(auth.user.lastLoginAt).toLocaleString('zh-CN') : '首次登录' }}</strong>
          </div>
        </div>
        <div class="profile-permissions">
          <div class="profile-permissions__head">
            <span>已授予权限</span>
            <small>{{ auth.permissions.length }} 项</small>
          </div>
          <div class="permission-chips">
            <span v-for="permission in auth.permissions" :key="permission">{{ permission }}</span>
          </div>
        </div>
      </div>
      <template #footer>
        <el-button type="primary" @click="profileOpen = false">知道了</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.app-shell {
  --sidebar-width: 248px;
  min-height: 100vh;
}

.app-shell.sidebar-collapsed {
  --sidebar-width: 82px;
}

.sidebar {
  position: fixed;
  z-index: 50;
  top: 0;
  bottom: 0;
  left: 0;
  display: flex;
  width: var(--sidebar-width);
  padding: 22px 15px 18px;
  overflow: hidden;
  flex-direction: column;
  color: #e2e8f0;
  background: linear-gradient(175deg, #0d1729 0%, #0b1220 58%, #09101b 100%);
  transition: width 0.24s cubic-bezier(0.22, 1, 0.36, 1), transform 0.24s ease;
}

.sidebar::before {
  position: absolute;
  top: 0;
  right: 0;
  left: 0;
  height: 220px;
  opacity: 0.38;
  background-image:
    linear-gradient(rgba(148, 163, 184, 0.08) 1px, transparent 1px),
    linear-gradient(90deg, rgba(148, 163, 184, 0.08) 1px, transparent 1px);
  background-size: 27px 27px;
  mask-image: linear-gradient(#000, transparent);
  content: "";
  pointer-events: none;
}

.sidebar-glow {
  position: absolute;
  top: -120px;
  left: -80px;
  width: 290px;
  height: 290px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(99, 102, 241, 0.23), transparent 65%);
  pointer-events: none;
}

.brand {
  position: relative;
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 11px;
  padding: 0 7px;
  outline: none;
}

.brand-copy {
  display: flex;
  min-width: 0;
  flex-direction: column;
  opacity: 1;
  transition: opacity 0.15s ease;
}

.brand-copy strong {
  color: #f8fafc;
  font-size: 16.5px;
  font-weight: 760;
  letter-spacing: -0.035em;
  line-height: 1.25;
}

.brand-copy small {
  color: #64748b;
  font-size: 7.5px;
  font-weight: 700;
  letter-spacing: 0.15em;
}

.workspace-chip {
  position: relative;
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 9px;
  min-width: 0;
  height: 52px;
  padding: 0 10px;
  margin: 26px 0 18px;
  border: 1px solid rgba(148, 163, 184, 0.11);
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.035);
  transition: opacity 0.14s ease;
}

.workspace-chip__avatar {
  display: grid;
  flex: 0 0 auto;
  width: 29px;
  height: 29px;
  border-radius: 8px;
  color: #c7d2fe;
  background: linear-gradient(135deg, rgba(99, 102, 241, 0.24), rgba(34, 211, 238, 0.1));
  font-size: 10.5px;
  font-weight: 750;
  place-items: center;
}

.workspace-chip__copy {
  min-width: 0;
}

.workspace-chip__copy strong {
  display: block;
  overflow: hidden;
  color: #cbd5e1;
  font-size: 11px;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.workspace-chip__copy span {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 2px;
  color: #64748b;
  font-size: 8.5px;
  white-space: nowrap;
}

.workspace-chip__copy i {
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: #34d399;
  box-shadow: 0 0 0 2px rgba(52, 211, 153, 0.12);
}

.workspace-chip__dot {
  margin-left: auto;
  color: #64748b;
  font-size: 13px;
  letter-spacing: 1px;
}

.sidebar-nav {
  flex: 1;
  overflow-x: hidden;
  overflow-y: auto;
  margin: 0 -5px;
  padding: 0 5px;
}

.sidebar-nav::-webkit-scrollbar {
  width: 4px;
}

.nav-group {
  margin-bottom: 18px;
}

.nav-group__label {
  padding: 0 11px 7px;
  color: #46556e;
  font-size: 8.5px;
  font-weight: 750;
  letter-spacing: 0.16em;
  text-transform: uppercase;
  white-space: nowrap;
}

.nav-link {
  position: relative;
  display: flex;
  align-items: center;
  gap: 11px;
  height: 41px;
  padding: 0 11px;
  margin-bottom: 3px;
  border-radius: 9px;
  color: #8896ab;
  font-size: 12.5px;
  font-weight: 540;
  outline: none;
  transition: color 0.16s ease, background 0.16s ease;
}

.nav-link:hover {
  color: #dbe4f1;
  background: rgba(255, 255, 255, 0.045);
}

.nav-link.is-active {
  color: #f8fafc;
  background: linear-gradient(90deg, rgba(99, 102, 241, 0.22), rgba(99, 102, 241, 0.07));
}

.nav-link.is-active .nav-icon {
  color: #a5b4fc;
}

.nav-active-bar {
  position: absolute;
  top: 50%;
  left: -5px;
  width: 2px;
  height: 0;
  border-radius: 0 2px 2px 0;
  background: linear-gradient(#818cf8, #22d3ee);
  transform: translateY(-50%);
  transition: height 0.2s ease;
}

.nav-link.is-active .nav-active-bar {
  height: 20px;
}

.nav-icon {
  flex: 0 0 auto;
  font-size: 16px;
}

.nav-label {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.nav-badge {
  margin-left: auto;
  padding: 1px 6px;
  border-radius: 999px;
  color: #a5b4fc;
  background: rgba(99, 102, 241, 0.16);
  font-size: 8.5px;
  font-weight: 700;
}

.sidebar-bottom {
  flex: 0 0 auto;
  padding-top: 14px;
}

.sidebar-tip {
  display: flex;
  gap: 9px;
  padding: 12px 10px;
  border: 1px solid rgba(148, 163, 184, 0.1);
  border-radius: 11px;
  background: linear-gradient(145deg, rgba(99, 102, 241, 0.08), rgba(34, 211, 238, 0.025));
}

.sidebar-tip__icon {
  display: grid;
  flex: 0 0 auto;
  width: 24px;
  height: 24px;
  border-radius: 7px;
  color: #818cf8;
  background: rgba(99, 102, 241, 0.12);
  place-items: center;
}

.sidebar-tip__icon svg {
  width: 14px;
  height: 14px;
}

.sidebar-tip strong {
  color: #aebbd0;
  font-size: 10px;
  font-weight: 650;
}

.sidebar-tip p {
  margin-top: 2px;
  color: #5c6b82;
  font-size: 8.5px;
  line-height: 1.55;
}

.sidebar-meta {
  display: flex;
  justify-content: space-between;
  padding: 13px 8px 0;
  color: #3c4a61;
  font-size: 8px;
  letter-spacing: 0.03em;
}

.sidebar-collapsed .sidebar {
  padding-right: 13px;
  padding-left: 13px;
}

.sidebar-collapsed .brand {
  justify-content: center;
  padding: 0;
}

.sidebar-collapsed .brand-copy,
.sidebar-collapsed .workspace-chip,
.sidebar-collapsed .nav-group__label,
.sidebar-collapsed .nav-label,
.sidebar-collapsed .nav-badge,
.sidebar-collapsed .sidebar-tip,
.sidebar-collapsed .sidebar-meta {
  display: none;
}

.sidebar-collapsed .sidebar-nav {
  margin-top: 28px;
}

.sidebar-collapsed .nav-group {
  margin-bottom: 12px;
}

.sidebar-collapsed .nav-link {
  justify-content: center;
  height: 44px;
  padding: 0;
}

.sidebar-collapsed .nav-link.is-active .nav-active-bar {
  left: -6px;
}

.sidebar-collapsed .sidebar-bottom {
  padding-top: 8px;
}

.main-wrap {
  min-height: 100vh;
  margin-left: var(--sidebar-width);
  transition: margin-left 0.24s cubic-bezier(0.22, 1, 0.36, 1);
}

.topbar {
  position: sticky;
  z-index: 30;
  top: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 70px;
  padding: 0 30px;
  gap: 18px;
  border-bottom: 1px solid rgba(226, 232, 240, 0.8);
  background: rgba(248, 250, 253, 0.86);
  backdrop-filter: blur(16px);
}

.topbar-left {
  display: flex;
  align-items: center;
  min-width: 0;
  gap: 13px;
}

.icon-button {
  display: grid;
  width: 34px;
  height: 34px;
  padding: 0;
  border: 1px solid var(--tf-border);
  border-radius: 9px;
  color: #64748b;
  background: #fff;
  cursor: pointer;
  place-items: center;
  transition: all 0.16s ease;
}

.icon-button:hover {
  color: #334155;
  border-color: #cfd8e6;
  box-shadow: 0 3px 8px rgba(15, 23, 42, 0.04);
}

.breadcrumb {
  display: flex;
  align-items: center;
  gap: 9px;
  min-width: 0;
  font-size: 12px;
}

.breadcrumb__group {
  color: #94a3b8;
  white-space: nowrap;
}

.breadcrumb__slash {
  color: #cbd5e1;
}

.breadcrumb strong {
  overflow: hidden;
  color: #334155;
  font-weight: 630;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.topbar-right {
  display: flex;
  align-items: center;
  gap: 14px;
}

.topbar-date {
  display: flex;
  align-items: center;
  gap: 6px;
  color: #8895a9;
  font-size: 10.5px;
  white-space: nowrap;
}

.user-trigger {  display: flex;
  align-items: center;
  gap: 8px;
  height: 42px;
  padding: 0 7px;
  border: none;
  border-radius: 10px;
  background: transparent;
  cursor: pointer;
  transition: background 0.16s ease;
}

.user-trigger:hover {
  background: rgba(255, 255, 255, 0.8);
}

.user-trigger__copy {
  display: flex;
  min-width: 80px;
  align-items: flex-start;
  flex-direction: column;
  gap: 1px;
}

.user-trigger__copy strong {
  overflow: hidden;
  max-width: 110px;
  color: #334155;
  font-size: 11.5px;
  font-weight: 650;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-trigger__copy small {
  color: #94a3b8;
  font-size: 9px;
}

.user-trigger__arrow {
  color: #94a3b8;
}

.content {
  min-height: calc(100vh - 70px);
  padding: 27px 30px 42px;
  background:
    radial-gradient(circle at 88% -4%, rgba(99, 102, 241, 0.055), transparent 30%),
    radial-gradient(circle at 12% 20%, rgba(34, 211, 238, 0.035), transparent 28%),
    var(--tf-bg);
}

.mobile-overlay {
  display: none;
}

.dropdown-profile {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 220px;
  padding: 9px 12px 12px;
  margin-bottom: 4px;
  border-bottom: 1px solid var(--tf-border);
}

.dropdown-profile strong {
  display: block;
  color: #1e293b;
  font-size: 12.5px;
  font-weight: 650;
}

.dropdown-profile span {
  display: block;
  margin-top: 2px;
  color: #94a3b8;
  font-size: 10px;
}

.user-dropdown :deep(.el-dropdown-menu__item) {
  font-size: 12px;
}

.user-dropdown :deep(.el-dropdown-menu__item .el-icon) {
  margin-right: 7px;
  font-size: 14px;
}

/* Profile */
.profile-card {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.profile-banner {
  position: relative;
  display: flex;
  align-items: center;
  gap: 13px;
  overflow: hidden;
  padding: 18px;
  border-radius: 14px;
  color: #fff;
  background: linear-gradient(135deg, #111b2f, #172554);
}

.profile-banner__pattern {
  position: absolute;
  inset: 0;
  opacity: 0.28;
  background-image:
    linear-gradient(rgba(255, 255, 255, 0.1) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.1) 1px, transparent 1px);
  background-size: 22px 22px;
  mask-image: linear-gradient(90deg, transparent, #000);
}

.profile-banner :deep(.user-avatar) {
  position: relative;
  z-index: 1;
  border: 3px solid rgba(255, 255, 255, 0.15);
}

.profile-banner__copy {
  position: relative;
  z-index: 1;
  min-width: 0;
}

.profile-banner__copy h3 {
  font-size: 17px;
  font-weight: 720;
}

.profile-banner__copy p {
  margin-top: 2px;
  color: #94a3b8;
  font-size: 10.5px;
}

.profile-role {
  position: relative;
  z-index: 1;
  padding: 4px 8px;
  margin-left: auto;
  border-radius: 999px;
  font-size: 9.5px;
  font-weight: 700;
  white-space: nowrap;
}

.profile-info-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 1px;
  overflow: hidden;
  border: 1px solid var(--tf-border);
  border-radius: 11px;
  background: var(--tf-border);
}

.profile-info-grid div {
  padding: 11px 13px;
  background: #fff;
}

.profile-info-grid span {
  display: block;
  margin-bottom: 2px;
  color: #94a3b8;
  font-size: 9.5px;
}

.profile-info-grid strong {
  display: block;
  overflow: hidden;
  color: #334155;
  font-size: 11.5px;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.profile-permissions__head {
  display: flex;
  justify-content: space-between;
  margin-bottom: 8px;
  color: #475569;
  font-size: 11px;
  font-weight: 620;
}

.profile-permissions__head small {
  color: #94a3b8;
  font-size: 9.5px;
  font-weight: 400;
}

.permission-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
  max-height: 110px;
  overflow-y: auto;
}

.permission-chips span {
  padding: 3px 7px;
  border: 1px solid #e9edf5;
  border-radius: 5px;
  color: #64748b;
  background: #f8fafc;
  font-family: "SFMono-Regular", Consolas, monospace;
  font-size: 8.5px;
}

.page-enter-active,
.page-leave-active {
  transition: opacity 0.18s ease, transform 0.18s ease;
}

.page-enter-from {
  opacity: 0;
  transform: translateY(6px);
}

.page-leave-to {
  opacity: 0;
  transform: translateY(-3px);
}

@media (max-width: 1024px) {
  .app-shell,
  .app-shell.sidebar-collapsed {
    --sidebar-width: 0px;
  }

  .sidebar {
    width: 248px;
    transform: translateX(-100%);
    box-shadow: 20px 0 50px -20px rgba(2, 6, 23, 0.5);
  }

  .mobile-sidebar-open .sidebar {
    transform: translateX(0);
  }

  /* 移动端始终展示完整侧边栏，不继承桌面折叠状态 */
  .sidebar-collapsed .brand {
    justify-content: flex-start;
    padding: 0 7px;
  }

  .sidebar-collapsed .brand-copy,
  .sidebar-collapsed .workspace-chip,
  .sidebar-collapsed .nav-group__label,
  .sidebar-collapsed .nav-label,
  .sidebar-collapsed .nav-badge,
  .sidebar-collapsed .sidebar-tip,
  .sidebar-collapsed .sidebar-meta {
    display: block;
  }

  .sidebar-collapsed .workspace-chip {
    display: flex;
  }

  .sidebar-collapsed .sidebar-nav {
    margin-top: 0;
  }

  .sidebar-collapsed .nav-group {
    margin-bottom: 18px;
  }

  .sidebar-collapsed .nav-link {
    justify-content: flex-start;
    height: 41px;
    padding: 0 11px;
  }

  .mobile-overlay {
    position: fixed;
    z-index: 45;
    inset: 0;
    display: block;
    opacity: 0;
    background: rgba(2, 6, 23, 0.45);
    pointer-events: none;
    transition: opacity 0.2s ease;
    backdrop-filter: blur(2px);
  }

  .mobile-overlay.is-visible {
    opacity: 1;
    pointer-events: auto;
  }

  .main-wrap {
    margin-left: 0;
  }

  .topbar {
    padding: 0 18px;
  }

  .topbar-date {
    display: none;
  }

  .content {
    padding: 22px 18px 34px;
  }
}

@media (max-width: 640px) {
  .topbar {
    height: 62px;
    padding: 0 14px;
  }

  .breadcrumb__group,
  .breadcrumb__slash {
    display: none;
  }

  .topbar-right {
    gap: 4px;
  }

  .user-trigger__copy,
  .user-trigger__arrow {
    display: none;
  }

  .user-trigger {
    padding: 0 3px;
  }

  .content {
    padding: 19px 14px 30px;
  }
}
</style>
