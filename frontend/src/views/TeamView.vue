<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import UserAvatar from '@/components/UserAvatar.vue'
import EmptyState from '@/components/EmptyState.vue'
import {
  createUser,
  getRoles,
  listUsers,
  resetUserPassword,
  updateUser,
} from '@/api/platform'
import { useAuthStore } from '@/stores/auth'
import { PAGE_SIZES, ROLE_META } from '@/utils/constants'
import { formatDateTime, fromNow } from '@/utils/date'
import type {
  RoleInfo,
  UserListParams,
  UserRecord,
} from '@/types'

const auth = useAuthStore()
const users = ref<UserRecord[]>([])
const roles = ref<RoleInfo[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const loading = ref(false)
const saving = ref(false)
const memberDialogOpen = ref(false)
const editingMember = ref<UserRecord | null>(null)
const memberFormRef = ref<FormInstance>()
const passwordDialogOpen = ref(false)
const passwordFormRef = ref<FormInstance>()
const passwordTarget = ref<UserRecord | null>(null)
const resettingPassword = ref(false)

const filters = reactive<{
  keyword: string
  roleCode: string
  status: number | ''
}>({
  keyword: '',
  roleCode: '',
  status: '',
})

const memberForm = reactive({
  username: '',
  password: '',
  realName: '',
  email: '',
  department: '',
  jobTitle: '',
  status: 1,
  roleCodes: [] as string[],
})

const passwordForm = reactive({
  newPassword: '',
  confirmPassword: '',
})

const isEditing = computed(() => Boolean(editingMember.value))
const isSelf = computed(() => editingMember.value?.id === auth.user?.id)
const dialogTitle = computed(() => (isEditing.value ? '编辑成员' : '邀请新成员'))
const scopeText = computed(() => (isEditing.value ? editingMember.value?.username : '新成员'))

const memberRules: FormRules = {
  username: [
    { required: true, message: '请输入登录账号', trigger: 'blur' },
    { pattern: /^[a-zA-Z0-9_]{3,32}$/, message: '账号需为 3-32 位字母、数字或下划线', trigger: 'blur' },
  ],
  password: [
    {
      validator: (_rule, value, callback) => {
        if (isEditing.value) return callback()
        if (!value) return callback(new Error('请输入初始密码'))
        if (!/^(?=.*[A-Za-z])(?=.*\d).{8,64}$/.test(value)) {
          return callback(new Error('密码需为 8-64 位且包含字母和数字'))
        }
        return callback()
      },
      trigger: 'blur',
    },
  ],
  realName: [{ required: true, message: '请输入成员姓名', trigger: 'blur' }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }],
  roleCodes: [{ type: 'array', required: true, min: 1, message: '请至少选择一个角色', trigger: 'change' }],
}

const passwordRules: FormRules = {
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { pattern: /^(?=.*[A-Za-z])(?=.*\d).{8,64}$/, message: '密码需为 8-64 位且包含字母和数字', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (value !== passwordForm.newPassword) {
          return callback(new Error('两次输入的密码不一致'))
        }
        return callback()
      },
      trigger: 'blur',
    },
  ],
}

onMounted(async () => {
  await Promise.all([loadUsers(), loadRoles()])
})

async function loadRoles() {
  try {
    roles.value = await getRoles()
  } catch {
    roles.value = []
  }
}

async function loadUsers() {
  loading.value = true
  try {
    const params: UserListParams = { page: page.value, size: size.value }
    if (filters.keyword.trim()) params.keyword = filters.keyword.trim()
    if (filters.roleCode) params.roleCode = filters.roleCode
    if (filters.status !== '') params.status = Number(filters.status)
    const result = await listUsers(params)
    users.value = result.items
    total.value = result.total
    if (result.total > 0 && page.value > result.totalPages) {
      page.value = Math.max(1, result.totalPages)
      await loadUsers()
    }
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  void loadUsers()
}

function resetFilters() {
  filters.keyword = ''
  filters.roleCode = ''
  filters.status = ''
  page.value = 1
  void loadUsers()
}

function pageChange(value: number) {
  page.value = value
  void loadUsers()
}

function sizeChange(value: number) {
  size.value = value
  page.value = 1
  void loadUsers()
}

function openCreate() {
  editingMember.value = null
  Object.assign(memberForm, {
    username: '',
    password: '',
    realName: '',
    email: '',
    department: '',
    jobTitle: '',
    status: 1,
    roleCodes: ['MEMBER'],
  })
  memberDialogOpen.value = true
  requestAnimationFrame(() => memberFormRef.value?.clearValidate())
}

function openEdit(member: UserRecord) {
  editingMember.value = member
  Object.assign(memberForm, {
    username: member.username,
    password: '',
    realName: member.realName,
    email: member.email || '',
    department: member.department || '',
    jobTitle: member.jobTitle || '',
    status: member.status,
    roleCodes: member.roles.map((role) => role.code),
  })
  memberDialogOpen.value = true
  requestAnimationFrame(() => memberFormRef.value?.clearValidate())
}

async function submitMember() {
  if (!memberFormRef.value) return
  const valid = await memberFormRef.value.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    if (editingMember.value) {
      await updateUser(editingMember.value.id, {
        realName: memberForm.realName.trim(),
        email: memberForm.email.trim() || undefined,
        department: memberForm.department.trim() || undefined,
        jobTitle: memberForm.jobTitle.trim() || undefined,
        status: memberForm.status,
        roleCodes: memberForm.roleCodes,
      })
      ElMessage.success('成员信息已更新')
    } else {
      await createUser({
        username: memberForm.username.trim(),
        password: memberForm.password,
        realName: memberForm.realName.trim(),
        email: memberForm.email.trim() || undefined,
        department: memberForm.department.trim() || undefined,
        jobTitle: memberForm.jobTitle.trim() || undefined,
        status: memberForm.status,
        roleCodes: memberForm.roleCodes,
      })
      ElMessage.success('成员创建成功')
    }
    memberDialogOpen.value = false
    await loadUsers()
  } finally {
    saving.value = false
  }
}

function openResetPassword(member: UserRecord) {
  passwordTarget.value = member
  passwordForm.newPassword = ''
  passwordForm.confirmPassword = ''
  passwordDialogOpen.value = true
  requestAnimationFrame(() => passwordFormRef.value?.clearValidate())
}

async function submitPasswordReset() {
  if (!passwordFormRef.value || !passwordTarget.value) return
  const valid = await passwordFormRef.value.validate().catch(() => false)
  if (!valid) return
  resettingPassword.value = true
  try {
    await resetUserPassword(passwordTarget.value.id, passwordForm.newPassword)
    ElMessage.success(`已重置 ${passwordTarget.value.realName} 的登录密码`)
    passwordDialogOpen.value = false
  } finally {
    resettingPassword.value = false
  }
}

function roleMeta(code: string) {
  return ROLE_META[code] || ROLE_META.MEMBER
}

function roleColor(role: RoleInfo) {
  return roleMeta(role.code).color
}

function roleBg(role: RoleInfo) {
  return roleMeta(role.code).bg
}
</script>

<template>
  <div class="tf-page team-page">
    <PageHeader
      kicker="People & access"
      title="团队管理"
      description="管理成员账号、角色与访问状态。角色决定能力边界，数据范围决定可见内容。"
    >
      <template #actions>
        <el-button type="primary" @click="openCreate">
          <el-icon><Plus /></el-icon>
          邀请成员
        </el-button>
      </template>
    </PageHeader>

    <section class="role-grid">
      <article
        v-for="role in roles"
        :key="role.id"
        class="role-card"
        :class="`role-card--${role.code.toLowerCase()}`"
      >
        <div class="role-card__top">
          <span class="role-symbol" :style="{ color: roleColor(role), background: roleBg(role) }">
            <svg v-if="role.code === 'ADMIN'" viewBox="0 0 22 22" fill="none"><path d="M11 2.8l7 3v5c0 4.3-2.9 7.4-7 8.9-4.1-1.5-7-4.6-7-8.9v-5l7-3z" stroke="currentColor" stroke-width="1.4" stroke-linejoin="round"/><path d="M8 10.8l2.1 2.1 4.2-4.2" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" stroke-linejoin="round"/></svg>
            <svg v-else-if="role.code === 'MANAGER'" viewBox="0 0 22 22" fill="none"><circle cx="8" cy="7" r="2.8" stroke="currentColor" stroke-width="1.4"/><path d="M2.8 17c.4-3.1 2.4-4.8 5.2-4.8 1.8 0 3.2.7 4.1 2" stroke="currentColor" stroke-width="1.4" stroke-linecap="round"/><path d="M14 10.5l1.3 2.6 2.9.4-2.1 2 .5 2.8-2.6-1.3-2.5 1.3.5-2.8-2.1-2 2.9-.4L14 10.5z" stroke="currentColor" stroke-width="1.2" stroke-linejoin="round"/></svg>
            <svg v-else viewBox="0 0 22 22" fill="none"><circle cx="11" cy="7" r="3" stroke="currentColor" stroke-width="1.4"/><path d="M4.5 18c.5-3.6 2.9-5.5 6.5-5.5s6 1.9 6.5 5.5" stroke="currentColor" stroke-width="1.4" stroke-linecap="round"/></svg>
          </span>
          <span class="role-code">{{ role.code }}</span>
        </div>
        <h3>{{ role.name }}</h3>
        <p>{{ role.description || roleMeta(role.code).summary }}</p>
        <div class="role-card__foot">
          <span class="role-dot" :style="{ background: roleColor(role) }" />
          {{ roleMeta(role.code).summary }}
        </div>
      </article>
    </section>

    <div class="filter-bar">
      <el-input
        v-model="filters.keyword"
        class="filter-bar__grow member-search"
        placeholder="搜索姓名、账号、邮箱或部门…"
        clearable
        :prefix-icon="Search"
        @keyup.enter="search"
        @clear="search"
      />
      <el-select v-model="filters.roleCode" placeholder="全部角色" clearable class="filter-select" @change="search">
        <el-option v-for="role in roles" :key="role.code" :label="role.name" :value="role.code" />
      </el-select>
      <el-select v-model="filters.status" placeholder="全部状态" clearable class="filter-select" @change="search">
        <el-option label="启用中" :value="1" />
        <el-option label="已停用" :value="0" />
      </el-select>
      <el-button type="primary" plain @click="search">查询</el-button>
      <el-button text @click="resetFilters">重置</el-button>
      <div class="filter-spacer" />
      <span class="toolbar-count">共 <strong>{{ total }}</strong> 位成员</span>
    </div>

    <section class="surface-card team-table-card" v-loading="loading">
      <el-table :data="users">
        <el-table-column label="成员" min-width="240">
          <template #default="{ row }">
            <div class="member-cell">
              <span class="member-avatar-wrap">
                <UserAvatar :name="row.realName" :avatar="row.avatar" :seed="row.id" :size="36" />
                <i :class="{ 'is-offline': row.status !== 1 }" />
              </span>
              <div class="member-copy">
                <strong>
                  {{ row.realName }}
                  <span v-if="row.id === auth.user?.id" class="self-badge">我</span>
                </strong>
                <span>@{{ row.username }} · {{ row.jobTitle || '成员' }}</span>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="部门" width="150">
          <template #default="{ row }">
            <span class="department-cell">{{ row.department || '未设置部门' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="角色" width="180">
          <template #default="{ row }">
            <div class="role-tags">
              <span
                v-for="role in row.roles"
                :key="role.code"
                class="role-tag"
                :style="{ color: roleColor(role), background: roleBg(role) }"
              >
                {{ role.name }}
              </span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="98">
          <template #default="{ row }">
            <span class="member-status" :class="{ 'is-disabled': row.status !== 1 }">
              <i />
              {{ row.status === 1 ? '启用中' : '已停用' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="最近登录" width="140">
          <template #default="{ row }">
            <div class="login-cell">
              <strong>{{ row.lastLoginAt ? fromNow(row.lastLoginAt) : '尚未登录' }}</strong>
              <span v-if="row.lastLoginAt">{{ formatDateTime(row.lastLoginAt, 'MM-DD HH:mm') }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="加入时间" width="112">
          <template #default="{ row }">
            <span class="joined-cell">{{ formatDateTime(row.createdAt, 'YYYY-MM-DD') }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="112" align="right">
          <template #default="{ row }">
            <div class="member-actions">
              <el-button link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
              <el-button link size="small" @click="openResetPassword(row)">重置密码</el-button>
            </div>
          </template>
        </el-table-column>
        <template #empty>
          <EmptyState title="没有匹配的成员" description="调整搜索条件，或邀请新的同事加入协作空间。" />
        </template>
      </el-table>

      <div v-if="total > 0" class="team-footer">
        <span class="team-footer__hint">账号与角色变更会即时生效，历史令牌将在过期后失效</span>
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

    <el-dialog
      v-model="memberDialogOpen"
      :title="dialogTitle"
      width="600px"
      :close-on-click-modal="false"
      align-center
    >
      <div class="member-dialog-intro">
        <span class="intro-avatar">
          <svg viewBox="0 0 24 24" fill="none"><circle cx="12" cy="8" r="3.2" stroke="currentColor" stroke-width="1.5"/><path d="M5 19c.5-4 3.2-6 7-6s6.5 2 7 6" stroke="currentColor" stroke-width="1.5" stroke-linecap="round"/></svg>
        </span>
        <div>
          <strong>{{ isEditing ? `正在编辑 ${editingMember?.realName}` : '邀请同事加入 TaskFlow' }}</strong>
          <p>{{ isEditing ? '修改资料、角色与状态，保存后立即生效。' : '创建账号并分配合适的角色，密码可稍后由管理员重置。' }}</p>
        </div>
      </div>

      <el-form ref="memberFormRef" :model="memberForm" :rules="memberRules" label-position="top">
        <div class="member-form-grid">
          <el-form-item label="登录账号" prop="username">
            <el-input v-model="memberForm.username" :disabled="isEditing" placeholder="字母、数字或下划线" />
          </el-form-item>
          <el-form-item label="成员姓名" prop="realName">
            <el-input v-model="memberForm.realName" placeholder="真实姓名" maxlength="50" />
          </el-form-item>
        </div>

        <el-form-item v-if="!isEditing" label="初始密码" prop="password">
          <el-input
            v-model="memberForm.password"
            type="password"
            show-password
            placeholder="8-64 位，需同时包含字母与数字"
          />
        </el-form-item>

        <div class="member-form-grid">
          <el-form-item label="邮箱" prop="email">
            <el-input v-model="memberForm.email" placeholder="name@company.com" />
          </el-form-item>
          <el-form-item label="所属部门">
            <el-input v-model="memberForm.department" placeholder="例如：设计部" maxlength="80" />
          </el-form-item>
        </div>

        <div class="member-form-grid">
          <el-form-item label="职位">
            <el-input v-model="memberForm.jobTitle" placeholder="例如：视觉设计师" maxlength="80" />
          </el-form-item>
          <el-form-item label="账号状态">
            <div class="status-switch-row">
              <el-switch
                v-model="memberForm.status"
                :active-value="1"
                :inactive-value="0"
                :disabled="isSelf"
              />
              <span>{{ memberForm.status === 1 ? '正常启用，可登录协作' : '已停用，无法登录系统' }}</span>
            </div>
            <p v-if="isSelf" class="form-hint">不能停用自己的账号。</p>
          </el-form-item>
        </div>

        <el-form-item label="成员角色" prop="roleCodes">
          <el-checkbox-group v-model="memberForm.roleCodes" class="role-picker">
            <label
              v-for="role in roles"
              :key="role.code"
              class="role-option"
              :class="{ 'is-selected': memberForm.roleCodes.includes(role.code) }"
            >
              <el-checkbox :value="role.code" />
              <span class="role-option__copy">
                <strong>{{ role.name }} <small>{{ role.code }}</small></strong>
                <em>{{ role.description || roleMeta(role.code).summary }}</em>
              </span>
              <span class="role-option__check" :style="{ color: roleColor(role) }">
                <svg viewBox="0 0 14 14" fill="none"><path d="M2.5 7.2l2.8 2.8 6-6" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/></svg>
              </span>
            </label>
          </el-checkbox-group>
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button :disabled="saving" @click="memberDialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitMember">
          {{ isEditing ? '保存变更' : '创建成员' }}
        </el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="passwordDialogOpen"
      title="重置登录密码"
      width="430px"
      :close-on-click-modal="false"
      align-center
    >
      <div class="password-intro">
        <span class="password-icon">
          <svg viewBox="0 0 22 22" fill="none"><rect x="4" y="9" width="14" height="9" rx="2" stroke="currentColor" stroke-width="1.5"/><path d="M7.2 9V6.7a3.8 3.8 0 017.6 0V9" stroke="currentColor" stroke-width="1.5"/><circle cx="11" cy="13.5" r="1.1" fill="currentColor"/></svg>
        </span>
        <p>正在为 <strong>{{ passwordTarget?.realName }}</strong> 设置新的登录密码，保存后旧密码立即失效。</p>
      </div>
      <el-form ref="passwordFormRef" :model="passwordForm" :rules="passwordRules" label-position="top">
        <el-form-item label="新密码" prop="newPassword">
          <el-input v-model="passwordForm.newPassword" type="password" show-password placeholder="8-64 位，包含字母与数字" />
        </el-form-item>
        <el-form-item label="确认新密码" prop="confirmPassword">
          <el-input v-model="passwordForm.confirmPassword" type="password" show-password placeholder="再次输入新密码" @keyup.enter="submitPasswordReset" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button :disabled="resettingPassword" @click="passwordDialogOpen = false">取消</el-button>
        <el-button type="primary" :loading="resettingPassword" @click="submitPasswordReset">确认重置</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.role-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.role-card {
  position: relative;
  overflow: hidden;
  padding: 17px 18px 15px;
  border: 1px solid var(--tf-border);
  border-radius: 16px;
  background:
    radial-gradient(circle at 100% 0, var(--role-glow, rgba(99, 102, 241, 0.05)), transparent 40%),
    #fff;
  transition: transform 0.18s ease, box-shadow 0.18s ease;
}

.role-card:hover {
  box-shadow: 0 14px 30px -24px rgba(15, 23, 42, 0.25);
  transform: translateY(-1px);
}

.role-card--admin {
  --role-glow: rgba(99, 102, 241, 0.1);
}

.role-card--manager {
  --role-glow: rgba(13, 148, 136, 0.08);
}

.role-card--member {
  --role-glow: rgba(100, 116, 139, 0.07);
}

.role-card__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 11px;
}

.role-symbol {
  display: grid;
  width: 34px;
  height: 34px;
  border-radius: 9px;
  place-items: center;
}

.role-symbol svg {
  width: 18px;
  height: 18px;
}

.role-code {
  color: #aab4c3;
  font-family: "SFMono-Regular", Consolas, monospace;
  font-size: 8px;
  letter-spacing: 0.08em;
}

.role-card h3 {
  color: #263449;
  font-size: 13px;
  font-weight: 680;
}

.role-card > p {
  margin-top: 3px;
  color: #94a3b8;
  font-size: 9.5px;
  line-height: 1.55;
}

.role-card__foot {
  display: flex;
  align-items: center;
  gap: 5px;
  padding-top: 10px;
  margin-top: 10px;
  border-top: 1px solid #f3f5f9;
  color: #a0acbd;
  font-size: 8.5px;
}

.role-dot {
  width: 4px;
  height: 4px;
  border-radius: 50%;
}

.member-search {
  max-width: 320px;
}

.filter-select {
  width: 122px;
}

.team-table-card {
  overflow: hidden;
}

.member-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.member-avatar-wrap {
  position: relative;
  display: flex;
}

.member-avatar-wrap > i {
  position: absolute;
  right: 0;
  bottom: 0;
  width: 8px;
  height: 8px;
  border: 2px solid #fff;
  border-radius: 50%;
  background: #34d399;
}

.member-avatar-wrap > i.is-offline {
  background: #cbd5e1;
}

.member-copy {
  min-width: 0;
}

.member-copy strong {
  display: flex;
  align-items: center;
  gap: 5px;
  color: #263449;
  font-size: 11.5px;
  font-weight: 620;
}

.member-copy > span {
  display: block;
  margin-top: 2px;
  overflow: hidden;
  color: #9aa6b8;
  font-size: 8.5px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.self-badge {
  padding: 1px 4px;
  border-radius: 4px;
  color: #6366f1;
  background: #eef2ff;
  font-size: 7px;
  font-weight: 600;
}

.department-cell {
  color: #64748b;
  font-size: 10px;
}

.role-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.role-tag {
  padding: 2px 6px;
  border-radius: 5px;
  font-size: 8.5px;
  font-weight: 600;
  white-space: nowrap;
}

.member-status {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: #059669;
  font-size: 9.5px;
}

.member-status i {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #10b981;
  box-shadow: 0 0 0 2px #ecfdf5;
}

.member-status.is-disabled {
  color: #94a3b8;
}

.member-status.is-disabled i {
  background: #cbd5e1;
  box-shadow: 0 0 0 2px #f1f5f9;
}

.login-cell strong {
  display: block;
  color: #6d7d93;
  font-size: 9.5px;
  font-weight: 500;
}

.login-cell span {
  display: block;
  margin-top: 1px;
  color: #aab4c3;
  font-size: 8px;
}

.joined-cell {
  color: #94a3b8;
  font-size: 9.5px;
}

.member-actions {
  display: flex;
  justify-content: flex-end;
  gap: 2px;
  white-space: nowrap;
}

.member-actions :deep(.el-button) {
  font-size: 9.5px;
}

.member-actions :deep(.el-button + .el-button) {
  margin-left: 5px;
}

.team-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 18px 2px;
  border-top: 1px solid #f1f4f9;
}

.team-footer__hint {
  color: #b0bac8;
  font-size: 8.5px;
}

.team-footer :deep(.el-pagination) {
  padding: 13px 4px;
}

.member-dialog-intro {
  display: flex;
  align-items: flex-start;
  gap: 11px;
  padding: 13px;
  margin-bottom: 17px;
  border: 1px solid #e9edf7;
  border-radius: 11px;
  background: #f9fbff;
}

.intro-avatar {
  display: grid;
  flex: 0 0 auto;
  width: 32px;
  height: 32px;
  border-radius: 8px;
  color: #6366f1;
  background: #eef2ff;
  place-items: center;
}

.intro-avatar svg {
  width: 18px;
  height: 18px;
}

.member-dialog-intro strong {
  display: block;
  color: #334155;
  font-size: 11.5px;
  font-weight: 650;
}

.member-dialog-intro p {
  margin-top: 2px;
  color: #94a3b8;
  font-size: 9.5px;
  line-height: 1.55;
}

.member-form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 14px;
}

.status-switch-row {
  display: flex;
  align-items: center;
  gap: 9px;
  width: 100%;
  height: 38px;
  color: #64748b;
  font-size: 9.5px;
}

.form-hint {
  margin-top: 3px;
  color: #b0bac8;
  font-size: 8.5px;
}

.role-picker {
  display: grid;
  width: 100%;
  gap: 6px;
}

.role-option {
  position: relative;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 9px 10px;
  border: 1px solid #edf1f7;
  border-radius: 9px;
  background: #fff;
  cursor: pointer;
  transition: border-color 0.15s ease, background 0.15s ease;
}

.role-option:hover {
  border-color: #d8e0ee;
}

.role-option.is-selected {
  border-color: #c7d2fe;
  background: #fbfcff;
}

.role-option :deep(.el-checkbox) {
  height: auto;
}

.role-option__copy {
  flex: 1;
  min-width: 0;
}

.role-option__copy strong {
  display: flex;
  align-items: center;
  gap: 5px;
  color: #334155;
  font-size: 10px;
  font-weight: 620;
}

.role-option__copy strong small {
  color: #aab4c3;
  font-family: "SFMono-Regular", Consolas, monospace;
  font-size: 7px;
  font-weight: 400;
}

.role-option__copy em {
  display: block;
  margin-top: 1px;
  color: #9aa6b8;
  font-size: 8.5px;
  font-style: normal;
}

.role-option__check {
  opacity: 0;
  transition: opacity 0.15s ease;
}

.role-option__check svg {
  width: 13px;
  height: 13px;
}

.role-option.is-selected .role-option__check {
  opacity: 1;
}

.password-intro {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 11px;
  margin-bottom: 15px;
  border: 1px solid #fef3c7;
  border-radius: 10px;
  background: #fffdf5;
}

.password-icon {
  display: grid;
  flex: 0 0 auto;
  width: 31px;
  height: 31px;
  border-radius: 8px;
  color: #b45309;
  background: #fffbeb;
  place-items: center;
}

.password-icon svg {
  width: 17px;
  height: 17px;
}

.password-intro p {
  color: #92704d;
  font-size: 9.5px;
  line-height: 1.55;
}

.password-intro strong {
  color: #78350f;
}

@media (max-width: 900px) {
  .role-grid {
    grid-template-columns: 1fr;
  }

  .role-card {
    display: none;
  }

  .role-card:nth-child(1) {
    display: block;
  }

  .member-search {
    max-width: none;
  }

  .filter-select {
    flex: 1;
    width: auto;
  }

  .team-footer {
    flex-direction: column;
    align-items: flex-end;
    padding: 7px 10px;
  }

  .team-footer__hint {
    display: none;
  }
}

@media (max-width: 640px) {
  .role-grid {
    display: none;
  }

  .member-form-grid {
    grid-template-columns: 1fr;
  }

  .member-dialog-intro {
    display: none;
  }
}
</style>
