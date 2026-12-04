<script setup lang="ts">
import { useRouter } from 'vue-router'
import BrandMark from '@/components/BrandMark.vue'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()

function goHome() {
  router.replace(auth.token ? '/dashboard' : '/login')
}
</script>

<template>
  <div class="not-found-page">
    <div class="not-found-grid" aria-hidden="true" />
    <div class="not-found-orb" aria-hidden="true" />
    <header class="nf-brand">
      <BrandMark :size="36" />
      <div>
        <strong>TaskFlow</strong>
        <span>企业级任务协作平台</span>
      </div>
    </header>
    <main class="nf-content">
      <div class="nf-code">404</div>
      <span class="nf-kicker">LOST IN THE WORKSPACE</span>
      <h1>这项任务不在当前视图里</h1>
      <p>你访问的页面可能已被移动、删除，或从未存在。回到工作台，继续推进真正重要的事。</p>
      <div class="nf-actions">
        <el-button size="large" @click="router.back()">返回上一页</el-button>
        <el-button size="large" type="primary" @click="goHome">
          {{ auth.token ? '回到工作台' : '返回登录' }}
        </el-button>
      </div>
    </main>
    <footer class="nf-footer">© 2026 TaskFlow · Build clarity into collaboration.</footer>
  </div>
</template>

<style scoped>
.not-found-page {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  padding: 40px;
  overflow: hidden;
  flex-direction: column;
  color: #e2e8f0;
  background:
    radial-gradient(circle at 80% 10%, rgba(34, 211, 238, 0.1), transparent 30%),
    radial-gradient(circle at 20% 90%, rgba(99, 102, 241, 0.2), transparent 35%),
    linear-gradient(145deg, #0c1627, #080e18);
}

.not-found-grid {
  position: absolute;
  inset: 0;
  opacity: 0.25;
  background-image:
    linear-gradient(rgba(148, 163, 184, 0.08) 1px, transparent 1px),
    linear-gradient(90deg, rgba(148, 163, 184, 0.08) 1px, transparent 1px);
  background-size: 42px 42px;
  mask-image: radial-gradient(circle, #000, transparent 75%);
}

.not-found-orb {
  position: absolute;
  top: 10%;
  right: 10%;
  width: 360px;
  height: 360px;
  border-radius: 50%;
  opacity: 0.3;
  background: radial-gradient(circle, rgba(99, 102, 241, 0.7), transparent 65%);
  filter: blur(10px);
  animation: tf-float 9s ease-in-out infinite;
}

.nf-brand {
  position: absolute;
  top: 30px;
  left: 40px;
  display: flex;
  align-items: center;
  gap: 10px;
}

.nf-brand > div {
  display: flex;
  flex-direction: column;
}

.nf-brand strong {
  color: #f8fafc;
  font-size: 16px;
  font-weight: 750;
  letter-spacing: -0.03em;
}

.nf-brand span {
  color: #56657c;
  font-size: 8px;
}

.nf-content {
  position: relative;
  z-index: 2;
  max-width: 540px;
  text-align: center;
}

.nf-code {
  color: transparent;
  background: linear-gradient(180deg, rgba(165, 180, 252, 0.95), rgba(99, 102, 241, 0.08));
  -webkit-background-clip: text;
  background-clip: text;
  font-size: clamp(100px, 17vw, 180px);
  font-weight: 800;
  letter-spacing: -0.09em;
  line-height: 0.95;
}

.nf-kicker {
  display: inline-block;
  margin-bottom: 12px;
  color: #818cf8;
  font-size: 8.5px;
  font-weight: 700;
  letter-spacing: 0.16em;
}

.nf-content h1 {
  color: #f8fafc;
  font-size: clamp(25px, 4vw, 36px);
  font-weight: 730;
  letter-spacing: -0.04em;
}

.nf-content p {
  max-width: 440px;
  margin: 13px auto 24px;
  color: #8493a9;
  font-size: 12px;
  line-height: 1.8;
}

.nf-actions {
  display: flex;
  justify-content: center;
  gap: 9px;
}

.nf-actions :deep(.el-button:not(.el-button--primary)) {
  border-color: rgba(148, 163, 184, 0.16);
  color: #cbd5e1;
  background: rgba(255, 255, 255, 0.05);
}

.nf-footer {
  position: absolute;
  bottom: 25px;
  color: #46556a;
  font-size: 8.5px;
}

@media (max-width: 600px) {
  .not-found-page {
    padding: 24px;
  }

  .nf-brand {
    top: 24px;
    left: 24px;
  }

  .nf-code {
    margin-bottom: 8px;
  }

  .nf-actions {
    flex-direction: column;
  }

  .nf-footer {
    display: none;
  }
}
</style>
