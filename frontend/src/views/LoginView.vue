<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { ArrowRight, Lock, User } from '@element-plus/icons-vue'
import BrandMark from '@/components/BrandMark.vue'
import UserAvatar from '@/components/UserAvatar.vue'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const formRef = ref<FormInstance>()
const loading = ref(false)
const remember = ref(Boolean(localStorage.getItem('taskflow_remembered_username')))

const form = reactive({
  username: localStorage.getItem('taskflow_remembered_username') || '',
  password: '',
})

const rules: FormRules = {
  username: [{ required: true, message: '请输入登录账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入登录密码', trigger: 'blur' }],
}

const demoAccounts = [
  { label: '管理员', username: 'admin', password: 'Admin@123', tone: 'indigo' },
  { label: '项目管理者', username: 'manager', password: 'Demo@123', tone: 'cyan' },
  { label: '团队成员', username: 'lina', password: 'Demo@123', tone: 'amber' },
]

function fillDemo(account: (typeof demoAccounts)[number]) {
  form.username = account.username
  form.password = account.password
  formRef.value?.clearValidate()
}

async function submit() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    await auth.login({ username: form.username.trim(), password: form.password })
    if (remember.value) localStorage.setItem('taskflow_remembered_username', form.username.trim())
    else localStorage.removeItem('taskflow_remembered_username')
    ElMessage.success(`欢迎回来，${auth.displayName}`)
    const redirect = typeof route.query.redirect === 'string' && route.query.redirect.startsWith('/')
      ? route.query.redirect
      : '/dashboard'
    await router.replace(redirect)
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <section class="login-visual">
      <div class="visual-grid" aria-hidden="true" />
      <div class="visual-orb visual-orb--one" aria-hidden="true" />
      <div class="visual-orb visual-orb--two" aria-hidden="true" />

      <header class="visual-brand">
        <BrandMark :size="38" />
        <div>
          <strong>TaskFlow</strong>
          <span>企业级任务协作平台</span>
        </div>
      </header>

      <div class="visual-content">
        <div class="visual-kicker">
          <span class="live-dot" />
          Enterprise collaboration, reimagined
        </div>
        <h1>
          让每一次协作，<br />
          都有<span>清晰的方向</span>。
        </h1>
        <p class="visual-desc">
          从任务拆解、状态流转到数据洞察，让团队在同一条轨道上高效推进。
          权限清晰、过程透明、结果可度量。
        </p>

        <div class="visual-features">
          <div class="feature-item">
            <span class="feature-icon">
              <svg viewBox="0 0 20 20" fill="none"><path d="M10 2.5l6 2.4v4.3c0 3.7-2.4 6.3-6 7.5-3.6-1.2-6-3.8-6-7.5V4.9L10 2.5z" stroke="currentColor" stroke-width="1.4"/><path d="M7 9.8l2 2 4-4" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" stroke-linejoin="round"/></svg>
            </span>
            <div>
              <strong>细粒度权限</strong>
              <small>JWT + RBAC 双重保障</small>
            </div>
          </div>
          <div class="feature-item">
            <span class="feature-icon">
              <svg viewBox="0 0 20 20" fill="none"><path d="M3 16V8M8 16V4M13 16v-5M18 16H2" stroke="currentColor" stroke-width="1.4" stroke-linecap="round"/></svg>
            </span>
            <div>
              <strong>实时数据洞察</strong>
              <small>趋势、负载与完成率</small>
            </div>
          </div>
          <div class="feature-item">
            <span class="feature-icon">
              <svg viewBox="0 0 20 20" fill="none"><path d="M4 3.5h9l3 3v10H4v-13z" stroke="currentColor" stroke-width="1.4" stroke-linejoin="round"/><path d="M7 8h6M7 11h6M7 14h3.5" stroke="currentColor" stroke-width="1.3" stroke-linecap="round"/></svg>
            </span>
            <div>
              <strong>全链路留痕</strong>
              <small>关键操作可追溯审计</small>
            </div>
          </div>
        </div>

        <div class="preview-card">
          <div class="preview-head">
            <div>
              <span>进行中的项目</span>
              <strong>Q4 品牌升级计划</strong>
            </div>
            <div class="preview-avatars">
              <UserAvatar name="李娜" :seed="3" :size="25" />
              <UserAvatar name="王强" :seed="4" :size="25" />
              <UserAvatar name="张伟" :seed="2" :size="25" />
              <span>+4</span>
            </div>
          </div>
          <div class="preview-progress">
            <span><i class="done" />视觉定稿</span>
            <span><i class="active" />研发联调</span>
            <span><i />验收发布</span>
          </div>
          <div class="preview-row">
            <span class="preview-check"><svg viewBox="0 0 12 12" fill="none"><path d="M2.5 6l2.3 2.3L9.5 3.6" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"/></svg></span>
            <span class="preview-title">完成发布会主视觉方案</span>
            <span class="preview-tag">高优先级</span>
            <span class="preview-date">今天 18:00</span>
          </div>
          <div class="preview-row preview-row--muted">
            <span class="preview-check preview-check--todo" />
            <span class="preview-title">客户数据看板 2.0 评审</span>
            <span class="preview-tag preview-tag--amber">待验收</span>
            <span class="preview-date">明天</span>
          </div>
        </div>
      </div>

      <footer class="visual-footer">
        <span>© 2026 TaskFlow</span>
        <span class="footer-divider" />
        <span>为高效团队而构建</span>
        <span class="footer-version">v1.0</span>
      </footer>
    </section>

    <section class="login-panel">
      <div class="mobile-brand">
        <BrandMark :size="38" />
        <div>
          <strong>TaskFlow</strong>
          <span>企业级任务协作平台</span>
        </div>
      </div>

      <div class="login-card">
        <div class="login-heading">
          <span class="login-kicker">WELCOME BACK</span>
          <h2>登录工作空间</h2>
          <p>输入你的企业账号，继续今天的协作。</p>
        </div>

        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-position="top"
          class="login-form"
          @submit.prevent="submit"
        >
          <el-form-item label="登录账号" prop="username">
            <el-input
              v-model="form.username"
              size="large"
              placeholder="请输入账号"
              autocomplete="username"
              :prefix-icon="User"
              @keyup.enter="submit"
            />
          </el-form-item>
          <el-form-item label="登录密码" prop="password">
            <el-input
              v-model="form.password"
              size="large"
              type="password"
              show-password
              placeholder="请输入密码"
              autocomplete="current-password"
              :prefix-icon="Lock"
              @keyup.enter="submit"
            />
          </el-form-item>

          <div class="login-options">
            <el-checkbox v-model="remember">记住账号</el-checkbox>
            <span class="security-hint">
              <svg viewBox="0 0 16 16" fill="none"><rect x="3.5" y="7" width="9" height="6" rx="1.4" stroke="currentColor" stroke-width="1.2"/><path d="M5.5 7V5.3a2.5 2.5 0 015 0V7" stroke="currentColor" stroke-width="1.2"/></svg>
              JWT 安全认证
            </span>
          </div>

          <el-button
            type="primary"
            size="large"
            class="login-submit"
            :loading="loading"
            native-type="submit"
            @click="submit"
          >
            进入工作空间
            <el-icon v-if="!loading" class="submit-arrow"><ArrowRight /></el-icon>
          </el-button>
        </el-form>

        <div class="demo-section">
          <div class="demo-title">
            <span>快速体验演示账号</span>
            <i />
          </div>
          <div class="demo-list">
            <button
              v-for="account in demoAccounts"
              :key="account.username"
              type="button"
              class="demo-account"
              :class="`demo-account--${account.tone}`"
              @click="fillDemo(account)"
            >
              <span class="demo-avatar">{{ account.label.slice(0, 1) }}</span>
              <span class="demo-copy">
                <strong>{{ account.label }}</strong>
                <small>{{ account.username }}</small>
              </span>
              <svg viewBox="0 0 14 14" fill="none"><path d="M3 7h8M7.5 3.5L11 7l-3.5 3.5" stroke="currentColor" stroke-width="1.2" stroke-linecap="round" stroke-linejoin="round"/></svg>
            </button>
          </div>
          <p class="demo-hint">点击账号自动填充，密码由服务器引导配置。</p>
        </div>
      </div>

      <footer class="panel-footer">
        <span>需要帮助？请联系企业管理员</span>
        <span>安全 · 稳定 · 可审计</span>
      </footer>
    </section>
  </div>
</template>

<style scoped>
.login-page {
  display: grid;
  min-height: 100vh;
  grid-template-columns: minmax(500px, 1.1fr) minmax(460px, 0.9fr);
  background: #f8fafc;
}

.login-visual {
  position: relative;
  display: flex;
  min-height: 100vh;
  padding: 34px 48px 26px;
  overflow: hidden;
  flex-direction: column;
  color: #e2e8f0;
  background:
    radial-gradient(circle at 80% 8%, rgba(34, 211, 238, 0.12), transparent 30%),
    radial-gradient(circle at 18% 90%, rgba(99, 102, 241, 0.24), transparent 37%),
    linear-gradient(145deg, #0c1627 0%, #0b1220 55%, #080e18 100%);
}

.visual-grid {
  position: absolute;
  inset: 0;
  opacity: 0.34;
  background-image:
    linear-gradient(rgba(148, 163, 184, 0.06) 1px, transparent 1px),
    linear-gradient(90deg, rgba(148, 163, 184, 0.06) 1px, transparent 1px);
  background-size: 44px 44px;
  mask-image: radial-gradient(circle at 45% 40%, #000, transparent 78%);
}

.visual-orb {
  position: absolute;
  border-radius: 50%;
  filter: blur(2px);
  pointer-events: none;
}

.visual-orb--one {
  top: 16%;
  right: -9%;
  width: 330px;
  height: 330px;
  opacity: 0.36;
  background: radial-gradient(circle at 35% 35%, rgba(99, 102, 241, 0.8), rgba(30, 64, 175, 0.07) 68%);
  animation: tf-float 9s ease-in-out infinite;
}

.visual-orb--two {
  bottom: -11%;
  left: -7%;
  width: 320px;
  height: 320px;
  opacity: 0.28;
  background: radial-gradient(circle at 55% 45%, rgba(34, 211, 238, 0.65), rgba(8, 145, 178, 0.05) 65%);
  animation: tf-float 12s ease-in-out infinite reverse;
}

.visual-brand {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  gap: 11px;
}

.visual-brand > div {
  display: flex;
  flex-direction: column;
}

.visual-brand strong {
  color: #f8fafc;
  font-size: 17px;
  font-weight: 760;
  letter-spacing: -0.035em;
  line-height: 1.2;
}

.visual-brand span {
  margin-top: 1px;
  color: #64748b;
  font-size: 9px;
  letter-spacing: 0.04em;
}

.visual-content {
  position: relative;
  z-index: 2;
  display: flex;
  flex: 1;
  max-width: 660px;
  justify-content: center;
  flex-direction: column;
  padding: 39px 12px 20px;
}

.visual-kicker {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  width: fit-content;
  padding: 5px 9px;
  margin-bottom: 21px;
  border: 1px solid rgba(148, 163, 184, 0.13);
  border-radius: 999px;
  color: #94a3b8;
  background: rgba(255, 255, 255, 0.025);
  font-size: 8.5px;
  font-weight: 650;
  letter-spacing: 0.09em;
  text-transform: uppercase;
}

.live-dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #34d399;
  box-shadow: 0 0 0 3px rgba(52, 211, 153, 0.12);
}

.visual-content h1 {
  max-width: 540px;
  color: #f8fafc;
  font-size: clamp(34px, 3.8vw, 53px);
  font-weight: 760;
  letter-spacing: -0.055em;
  line-height: 1.2;
}

.visual-content h1 span {
  color: transparent;
  background: linear-gradient(100deg, #a5b4fc 10%, #67e8f9 75%);
  -webkit-background-clip: text;
  background-clip: text;
}

.visual-desc {
  max-width: 460px;
  margin-top: 17px;
  color: #8b9bb2;
  font-size: 12.5px;
  line-height: 1.85;
}

.visual-features {
  display: flex;
  flex-wrap: wrap;
  gap: 17px 22px;
  margin: 30px 0 31px;
}

.feature-item {
  display: flex;
  align-items: center;
  gap: 9px;
}

.feature-icon {
  display: grid;
  width: 31px;
  height: 31px;
  border: 1px solid rgba(148, 163, 184, 0.12);
  border-radius: 8px;
  color: #818cf8;
  background: rgba(255, 255, 255, 0.035);
  place-items: center;
}

.feature-icon svg {
  width: 16px;
  height: 16px;
}

.feature-item strong {
  display: block;
  color: #cbd5e1;
  font-size: 10px;
  font-weight: 600;
}

.feature-item small {
  display: block;
  margin-top: 1px;
  color: #56657c;
  font-size: 8.5px;
}

.preview-card {
  width: min(100%, 520px);
  padding: 18px 19px 12px;
  border: 1px solid rgba(148, 163, 184, 0.13);
  border-radius: 17px;
  background: linear-gradient(145deg, rgba(255, 255, 255, 0.07), rgba(255, 255, 255, 0.025));
  box-shadow: 0 30px 70px -40px rgba(0, 0, 0, 0.7), inset 0 1px 0 rgba(255, 255, 255, 0.04);
  backdrop-filter: blur(18px);
  transform: perspective(1000px) rotateX(1.5deg) rotateY(-1deg);
}

.preview-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.preview-head > div:first-child span {
  display: block;
  margin-bottom: 2px;
  color: #64748b;
  font-size: 8px;
  letter-spacing: 0.06em;
}

.preview-head > div:first-child strong {
  display: block;
  color: #e2e8f0;
  font-size: 12.5px;
  font-weight: 650;
}

.preview-avatars {
  display: flex;
  align-items: center;
}

.preview-avatars :deep(.user-avatar) {
  margin-left: -6px;
  border: 2px solid #131d30;
}

.preview-avatars :deep(.user-avatar:first-child) {
  margin-left: 0;
}

.preview-avatars > span {
  display: grid;
  width: 25px;
  height: 25px;
  margin-left: -6px;
  border: 2px solid #131d30;
  border-radius: 50%;
  color: #94a3b8;
  background: #1a263b;
  font-size: 7.5px;
  font-weight: 700;
  place-items: center;
}

.preview-progress {
  display: flex;
  align-items: center;
  gap: 0;
  padding: 14px 0 11px;
  margin: 12px 0 5px;
  border-top: 1px solid rgba(148, 163, 184, 0.09);
  border-bottom: 1px solid rgba(148, 163, 184, 0.09);
}

.preview-progress span {
  position: relative;
  display: flex;
  flex: 1;
  align-items: center;
  gap: 5px;
  color: #5e6d84;
  font-size: 8px;
}

.preview-progress span:not(:last-child)::after {
  height: 1px;
  flex: 1;
  margin: 0 7px;
  background: rgba(148, 163, 184, 0.14);
  content: "";
}

.preview-progress i {
  width: 5px;
  height: 5px;
  border: 1px solid #475569;
  border-radius: 50%;
  background: transparent;
}

.preview-progress i.done {
  border-color: #34d399;
  background: #34d399;
}

.preview-progress i.active {
  border-color: #818cf8;
  background: #818cf8;
  box-shadow: 0 0 0 3px rgba(129, 140, 248, 0.12);
}

.preview-row {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 35px;
}

.preview-check {
  display: grid;
  width: 15px;
  height: 15px;
  border-radius: 50%;
  color: #0b1220;
  background: #34d399;
  place-items: center;
}

.preview-check svg {
  width: 10px;
  height: 10px;
}

.preview-check--todo {
  border: 1px solid #475569;
  background: transparent;
}

.preview-title {
  overflow: hidden;
  color: #b6c2d3;
  font-size: 9.5px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.preview-tag {
  padding: 2px 6px;
  margin-left: auto;
  border-radius: 4px;
  color: #fda4af;
  background: rgba(244, 63, 94, 0.11);
  font-size: 7.5px;
  white-space: nowrap;
}

.preview-tag--amber {
  color: #fcd34d;
  background: rgba(245, 158, 11, 0.11);
}

.preview-date {
  width: 50px;
  color: #526176;
  font-size: 7.5px;
  text-align: right;
  white-space: nowrap;
}

.preview-row--muted {
  opacity: 0.82;
}

.visual-footer {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  gap: 9px;
  color: #46556a;
  font-size: 8.5px;
}

.footer-divider {
  width: 2px;
  height: 2px;
  border-radius: 50%;
  background: #46556a;
}

.footer-version {
  margin-left: auto;
  font-family: "SFMono-Regular", Consolas, monospace;
}

/* Right panel */
.login-panel {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 42px 54px;
  flex-direction: column;
  background:
    radial-gradient(circle at 88% 4%, rgba(99, 102, 241, 0.065), transparent 24%),
    #f9fbfd;
}

.mobile-brand {
  display: none;
}

.login-card {
  width: 100%;
  max-width: 400px;
  animation: tf-fade-up 0.55s cubic-bezier(0.22, 1, 0.36, 1) both;
}

.login-heading {
  margin-bottom: 28px;
}

.login-kicker {
  color: #6366f1;
  font-size: 8.5px;
  font-weight: 750;
  letter-spacing: 0.15em;
}

.login-heading h2 {
  margin-top: 8px;
  color: #0f172a;
  font-size: 30px;
  font-weight: 760;
  letter-spacing: -0.045em;
  line-height: 1.25;
}

.login-heading p {
  margin-top: 8px;
  color: #8491a6;
  font-size: 12px;
}

.login-form :deep(.el-form-item) {
  margin-bottom: 19px;
}

.login-form :deep(.el-form-item__label) {
  padding-bottom: 6px;
  color: #475569;
  font-size: 11.5px;
  font-weight: 620;
}

.login-form :deep(.el-input__wrapper) {
  padding: 2px 13px;
  border-radius: 10px;
  background: #fff;
  box-shadow: 0 0 0 1px #e3e9f2 inset, 0 1px 2px rgba(15, 23, 42, 0.02);
}

.login-form :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px #6366f1 inset, 0 0 0 3px rgba(99, 102, 241, 0.08);
}

.login-form :deep(.el-input__inner) {
  height: 42px;
  color: #1e293b;
  font-size: 12.5px;
}

.login-form :deep(.el-input__prefix) {
  margin-right: 5px;
  color: #a5b0c2;
  font-size: 15px;
}

.login-options {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: -3px 0 19px;
}

.login-options :deep(.el-checkbox__label) {
  color: #64748b;
  font-size: 11px;
}

.security-hint {
  display: flex;
  align-items: center;
  gap: 4px;
  color: #a0aec0;
  font-size: 9px;
}

.security-hint svg {
  width: 12px;
  height: 12px;
}

.login-submit {
  width: 100%;
  height: 45px;
  border-radius: 10px;
  font-size: 12.5px;
  letter-spacing: 0.01em;
  box-shadow: 0 11px 24px -12px rgba(79, 70, 229, 0.65);
}

.submit-arrow {
  margin-left: 6px;
  transition: transform 0.18s ease;
}

.login-submit:hover .submit-arrow {
  transform: translateX(3px);
}

.demo-section {
  margin-top: 30px;
}

.demo-title {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 11px;
  color: #94a3b8;
  font-size: 9px;
  font-weight: 550;
}

.demo-title i {
  height: 1px;
  flex: 1;
  background: linear-gradient(90deg, #e9edf4, transparent);
}

.demo-list {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 7px;
}

.demo-account {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  padding: 8px;
  border: 1px solid #e9edf5;
  border-radius: 9px;
  background: #fff;
  text-align: left;
  cursor: pointer;
  transition: all 0.16s ease;
}

.demo-account:hover {
  border-color: #c7d2fe;
  box-shadow: 0 5px 12px -8px rgba(79, 70, 229, 0.35);
  transform: translateY(-1px);
}

.demo-avatar {
  display: grid;
  flex: 0 0 auto;
  width: 23px;
  height: 23px;
  border-radius: 6px;
  color: #6366f1;
  background: #eef2ff;
  font-size: 9px;
  font-weight: 700;
  place-items: center;
}

.demo-account--cyan .demo-avatar {
  color: #0e7490;
  background: #ecfeff;
}

.demo-account--amber .demo-avatar {
  color: #b45309;
  background: #fffbeb;
}

.demo-copy {
  display: flex;
  min-width: 0;
  flex-direction: column;
}

.demo-copy strong {
  overflow: hidden;
  color: #475569;
  font-size: 9px;
  font-weight: 620;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.demo-copy small {
  overflow: hidden;
  color: #a5b0c0;
  font-size: 7.5px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.demo-account > svg {
  display: none;
  width: 11px;
  height: 11px;
  margin-left: auto;
  color: #a5b4fc;
}

.demo-account:hover > svg {
  display: block;
}

.demo-hint {
  margin-top: 9px;
  color: #aab4c3;
  font-size: 8.5px;
  text-align: center;
}

.panel-footer {
  position: absolute;
  right: 54px;
  bottom: 26px;
  left: 54px;
  display: flex;
  justify-content: space-between;
  color: #aab4c3;
  font-size: 8px;
}

@media (max-width: 1100px) {
  .login-page {
    grid-template-columns: minmax(440px, 1fr) minmax(420px, 0.9fr);
  }

  .login-visual {
    padding: 30px 34px 24px;
  }

  .preview-card {
    display: none;
  }

  .visual-content {
    padding-top: 20px;
  }
}

@media (max-width: 880px) {
  .login-page {
    display: block;
    min-height: 100vh;
    background:
      radial-gradient(circle at 10% 0%, rgba(99, 102, 241, 0.09), transparent 35%),
      #f9fbfd;
  }

  .login-visual {
    display: none;
  }

  .login-panel {
    min-height: 100vh;
    padding: 34px 24px 70px;
    background: transparent;
  }

  .mobile-brand {
    display: flex;
    align-items: center;
    align-self: flex-start;
    width: 100%;
    max-width: 400px;
    gap: 10px;
    margin-bottom: 42px;
  }

  .mobile-brand > div {
    display: flex;
    flex-direction: column;
  }

  .mobile-brand strong {
    color: #0f172a;
    font-size: 16px;
    font-weight: 760;
    letter-spacing: -0.03em;
    line-height: 1.2;
  }

  .mobile-brand span {
    color: #94a3b8;
    font-size: 8.5px;
  }

  .panel-footer {
    right: 24px;
    bottom: 22px;
    left: 24px;
  }
}

@media (max-width: 480px) {
  .login-panel {
    justify-content: flex-start;
    padding: 28px 20px 68px;
  }

  .mobile-brand {
    margin-bottom: 54px;
  }

  .login-heading h2 {
    font-size: 27px;
  }

  .demo-list {
    grid-template-columns: 1fr;
  }

  .demo-account > svg {
    display: block;
  }

  .panel-footer span:last-child {
    display: none;
  }
}
</style>
