<script setup lang="ts">
import { useRouter } from 'vue-router'
import EmptyState from '@/components/EmptyState.vue'

const router = useRouter()
</script>

<template>
  <div class="forbidden-page">
    <div class="surface-card forbidden-card">
      <div class="forbidden-code">403</div>
      <EmptyState
        title="这扇门暂时不对你开放"
        description="当前账号没有访问该页面的权限。你可以返回工作台，或联系管理员调整角色。"
      >
        <div class="forbidden-actions">
          <el-button @click="router.back()">返回上一页</el-button>
          <el-button type="primary" @click="router.replace('/dashboard')">回到工作台</el-button>
        </div>
      </EmptyState>
    </div>
  </div>
</template>

<style scoped>
.forbidden-page {
  display: grid;
  min-height: calc(100vh - 150px);
  place-items: center;
}

.forbidden-card {
  position: relative;
  width: min(100%, 560px);
  overflow: hidden;
  padding: 40px;
}

.forbidden-code {
  position: absolute;
  top: -32px;
  right: 10px;
  color: #f4f6fc;
  font-size: 150px;
  font-weight: 800;
  letter-spacing: -0.08em;
  line-height: 1;
  pointer-events: none;
}

.forbidden-actions {
  display: flex;
  gap: 8px;
}

@media (max-width: 560px) {
  .forbidden-card {
    padding: 20px;
  }
}
</style>
