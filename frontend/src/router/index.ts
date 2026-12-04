import { createRouter, createWebHistory } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

declare module 'vue-router' {
  interface RouteMeta {
    title?: string
    public?: boolean
    permission?: string
    navGroup?: string
  }
}

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  scrollBehavior: () => ({ top: 0 }),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/LoginView.vue'),
      meta: { title: '登录', public: true },
    },
    {
      path: '/',
      component: () => import('@/layouts/AppLayout.vue'),
      redirect: '/dashboard',
      children: [
        {
          path: 'dashboard',
          name: 'dashboard',
          component: () => import('@/views/DashboardView.vue'),
          meta: { title: '数据看板', permission: 'DASHBOARD_VIEW', navGroup: '工作台' },
        },
        {
          path: 'tasks',
          name: 'tasks',
          component: () => import('@/views/TasksView.vue'),
          meta: { title: '任务中心', permission: 'TASK_VIEW', navGroup: '协作' },
        },
        {
          path: 'files',
          name: 'files',
          component: () => import('@/views/FilesView.vue'),
          meta: { title: '文件中心', permission: 'FILE_VIEW', navGroup: '协作' },
        },
        {
          path: 'team',
          name: 'team',
          component: () => import('@/views/TeamView.vue'),
          meta: { title: '团队管理', permission: 'USER_MANAGE', navGroup: '管理' },
        },
        {
          path: 'logs',
          name: 'logs',
          component: () => import('@/views/LogsView.vue'),
          meta: { title: '操作日志', permission: 'LOG_VIEW', navGroup: '管理' },
        },
        {
          path: '403',
          name: 'forbidden',
          component: () => import('@/views/ForbiddenView.vue'),
          meta: { title: '无权访问' },
        },
      ],
    },
    {
      path: '/:pathMatch(.*)*',
      name: 'not-found',
      component: () => import('@/views/NotFoundView.vue'),
      meta: { title: '页面不存在' },
    },
  ],
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  const title = to.meta.title ? `${to.meta.title} · TaskFlow` : 'TaskFlow · 企业级任务协作平台'
  document.title = title

  if (to.meta.public) {
    if (to.name === 'login' && auth.token) {
      const valid = await auth.ensureLoaded()
      if (valid) {
        const redirect = typeof to.query.redirect === 'string' ? to.query.redirect : '/dashboard'
        return redirect.startsWith('/') ? redirect : '/dashboard'
      }
    }
    return true
  }

  if (!auth.token) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  const valid = await auth.ensureLoaded()
  if (!valid) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  if (to.meta.permission && !auth.hasPermission(to.meta.permission)) {
    ElMessage.warning('当前账号没有访问该页面的权限')
    return { name: 'forbidden' }
  }

  return true
})

export default router
