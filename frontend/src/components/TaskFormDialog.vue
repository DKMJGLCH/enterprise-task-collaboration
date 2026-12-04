<script setup lang="ts">
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import dayjs from 'dayjs'
import UserAvatar from '@/components/UserAvatar.vue'
import { createTask, updateTask } from '@/api/tasks'
import { useAuthStore } from '@/stores/auth'
import { TASK_PRIORITY_META, TASK_PRIORITY_OPTIONS } from '@/utils/constants'
import type { TaskItem, TaskPayload, TaskPriority, UserBrief } from '@/types'

const props = defineProps<{
  modelValue: boolean
  task?: TaskItem | null
  users: UserBrief[]
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  saved: [task: TaskItem]
}>()

const auth = useAuthStore()
const formRef = ref<FormInstance>()
const saving = ref(false)

interface FormModel {
  title: string
  description: string
  priority: TaskPriority
  assigneeId?: number
  dueDate: string | null
  progress: number
}

const form = reactive<FormModel>({
  title: '',
  description: '',
  priority: 'MEDIUM',
  assigneeId: auth.user?.id,
  dueDate: null,
  progress: 0,
})

const canAssign = computed(() => auth.hasPermission('TASK_ASSIGN'))
const isEdit = computed(() => Boolean(props.task))
const title = computed(() => (isEdit.value ? '编辑任务' : '创建新任务'))
const selectedAssignee = computed(() => props.users.find((item) => item.id === form.assigneeId))

const rules: FormRules = {
  title: [
    { required: true, message: '请输入任务标题', trigger: 'blur' },
    { max: 200, message: '标题不能超过 200 个字符', trigger: 'blur' },
  ],
}

function resetForm() {
  const task = props.task
  form.title = task?.title || ''
  form.description = task?.description || ''
  form.priority = task?.priority || 'MEDIUM'
  form.assigneeId = task ? task.assignee?.id : auth.user?.id
  form.dueDate = task?.dueDate ? dayjs(task.dueDate).format('YYYY-MM-DDTHH:mm:ss') : null
  form.progress = task?.progress ?? 0
  nextTick(() => formRef.value?.clearValidate())
}

watch(
  () => props.modelValue,
  (open) => {
    if (open) resetForm()
  },
  { immediate: true },
)

function close() {
  if (saving.value) return
  emit('update:modelValue', false)
}

async function submit() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  const payload: TaskPayload = {
    title: form.title.trim(),
    description: form.description.trim() || undefined,
    priority: form.priority,
    dueDate: form.dueDate || null,
    progress: form.progress,
  }
  if (canAssign.value) {
    payload.assigneeId = form.assigneeId ?? null
  }

  saving.value = true
  try {
    let saved: TaskItem
    if (props.task) {
      saved = await updateTask(props.task.id, { ...payload, version: props.task.version })
    } else {
      saved = await createTask(payload)
    }
    ElMessage.success(isEdit.value ? '任务已更新' : '任务创建成功')
    emit('saved', saved)
    emit('update:modelValue', false)
  } finally {
    saving.value = false
  }
}

function pickPriority(priority: TaskPriority) {
  form.priority = priority
}
</script>

<template>
  <el-dialog
    :model-value="modelValue"
    :title="title"
    width="640px"
    :close-on-click-modal="false"
    :show-close="!saving"
    align-center
    @update:model-value="emit('update:modelValue', $event)"
    @close="close"
  >
    <div class="task-form-intro">
      <span class="task-form-intro__mark">
        <svg viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <path d="M9 6h11M9 12h11M9 18h7M4 6l1.2 1.2L7 5.5M4 12l1.2 1.2L7 11.5M4 18l1.2 1.2L7 17.5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" />
        </svg>
      </span>
      <div>
        <strong>{{ isEdit ? '保持目标与上下文最新' : '把想法变成可推进的协作任务' }}</strong>
        <p>清晰的负责人、优先级与截止时间，让团队对齐更轻松。</p>
      </div>
    </div>

    <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="submit">
      <el-form-item label="任务标题" prop="title">
        <el-input
          v-model="form.title"
          maxlength="200"
          show-word-limit
          placeholder="例如：完成 Q4 品牌发布会主视觉方案"
          size="large"
          :autofocus="true"
        />
      </el-form-item>

      <el-form-item label="任务描述">
        <el-input
          v-model="form.description"
          type="textarea"
          :rows="4"
          maxlength="10000"
          show-word-limit
          resize="none"
          placeholder="补充目标、交付标准、背景信息或参考链接…"
        />
      </el-form-item>

      <div class="form-grid">
        <el-form-item label="优先级">
          <div class="priority-picker">
            <button
              v-for="item in TASK_PRIORITY_OPTIONS"
              :key="item.value"
              type="button"
              class="priority-chip"
              :class="{ 'is-active': form.priority === item.value }"
              :style="{
                '--priority-color': TASK_PRIORITY_META[item.value].color,
                '--priority-bg': TASK_PRIORITY_META[item.value].bg,
              }"
              @click="pickPriority(item.value)"
            >
              <i />
              {{ item.label }}
            </button>
          </div>
        </el-form-item>

        <el-form-item label="截止时间">
          <el-date-picker
            v-model="form.dueDate"
            type="datetime"
            format="YYYY-MM-DD HH:mm"
            value-format="YYYY-MM-DDTHH:mm:ss"
            placeholder="选择截止时间"
            :teleported="true"
            style="width: 100%"
          />
        </el-form-item>
      </div>

      <div class="form-grid">
        <el-form-item label="任务负责人">
          <template v-if="canAssign">
            <el-select
              v-model="form.assigneeId"
              placeholder="选择负责人"
              clearable
              filterable
              style="width: 100%"
            >
              <el-option
                v-for="user in users"
                :key="user.id"
                :label="user.realName"
                :value="user.id"
              >
                <div class="user-option">
                  <UserAvatar :name="user.realName" :avatar="user.avatar" :seed="user.id" :size="26" />
                  <span>{{ user.realName }}</span>
                  <small>{{ user.department || user.username }}</small>
                </div>
              </el-option>
            </el-select>
            <div v-if="selectedAssignee" class="field-hint">
              当前负责人：{{ selectedAssignee.realName }} · {{ selectedAssignee.department || '—' }}
            </div>
          </template>
          <div v-else class="assignee-locked">
            <UserAvatar :name="selectedAssignee?.realName" :avatar="selectedAssignee?.avatar" :size="28" />
            <span>{{ selectedAssignee?.realName || '我自己' }}</span>
            <small>仅管理者可重新分配</small>
          </div>
        </el-form-item>

        <el-form-item label="完成进度">
          <div class="progress-field">
            <el-slider v-model="form.progress" :step="5" :show-tooltip="false" />
            <span class="progress-field__value">{{ form.progress }}%</span>
          </div>
        </el-form-item>
      </div>
    </el-form>

    <template #footer>
      <div class="form-footer">
        <span class="form-footer__tip">
          {{ isEdit ? '保存后版本号自动更新' : '创建后可在详情中推进状态与协作' }}
        </span>
        <div class="form-footer__actions">
          <el-button :disabled="saving" @click="close">取消</el-button>
          <el-button type="primary" :loading="saving" @click="submit">
            {{ isEdit ? '保存修改' : '创建任务' }}
          </el-button>
        </div>
      </div>
    </template>
  </el-dialog>
</template>

<style scoped>
.task-form-intro {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  margin-bottom: 18px;
  padding: 13px 14px;
  border: 1px solid #e4e9ff;
  border-radius: 13px;
  background: linear-gradient(135deg, #f7f8ff, #fbfdff);
}

.task-form-intro__mark {
  display: grid;
  flex: 0 0 auto;
  width: 34px;
  height: 34px;
  place-items: center;
  border-radius: 9px;
  color: #4f46e5;
  background: #fff;
  box-shadow: 0 6px 14px -8px rgba(79, 70, 229, 0.45);
}

.task-form-intro__mark svg {
  width: 19px;
  height: 19px;
}

.task-form-intro strong {
  display: block;
  color: #1e293b;
  font-size: 12.5px;
  font-weight: 680;
}

.task-form-intro p {
  margin-top: 2px;
  color: #7c8aa0;
  font-size: 11.5px;
  line-height: 1.55;
}

.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 16px;
}

.priority-picker {
  display: flex;
  gap: 6px;
}

.priority-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 38px;
  padding: 0 11px;
  border: 1px solid var(--tf-border);
  border-radius: 9px;
  color: #64748b;
  background: #fff;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.16s ease;
}

.priority-chip i {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: currentColor;
  opacity: 0.6;
}

.priority-chip:hover {
  border-color: #cbd5e1;
  background: #f8fafc;
}

.priority-chip.is-active {
  border-color: color-mix(in srgb, var(--priority-color) 42%, transparent);
  color: var(--priority-color);
  background: var(--priority-bg);
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--priority-color) 8%, transparent);
}

.priority-chip.is-active i {
  opacity: 1;
}

.progress-field {
  display: flex;
  align-items: center;
  width: 100%;
  gap: 13px;
}

.progress-field :deep(.el-slider) {
  flex: 1;
}

.progress-field__value {
  min-width: 42px;
  padding: 3px 7px;
  border: 1px solid #e4e9f2;
  border-radius: 7px;
  color: #4f46e5;
  background: #f8faff;
  font-size: 11.5px;
  font-weight: 700;
  text-align: center;
}

.field-hint {
  width: 100%;
  margin-top: 5px;
  color: #94a3b8;
  font-size: 11px;
}

.assignee-locked {
  display: flex;
  align-items: center;
  width: 100%;
  height: 38px;
  gap: 8px;
  padding: 0 10px;
  border: 1px dashed #dbe2ee;
  border-radius: 9px;
  color: #475569;
  background: #f8fafc;
  font-size: 12px;
}

.assignee-locked small {
  margin-left: auto;
  color: #94a3b8;
  font-size: 10.5px;
}

.user-option {
  display: flex;
  align-items: center;
  gap: 9px;
}

.user-option small {
  margin-left: auto;
  color: #94a3b8;
  font-size: 11px;
}

.form-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.form-footer__tip {
  color: #94a3b8;
  font-size: 11px;
}

.form-footer__actions {
  display: flex;
  gap: 8px;
}

@media (max-width: 640px) {
  .form-grid {
    grid-template-columns: 1fr;
  }

  .form-footer {
    align-items: stretch;
    flex-direction: column;
  }

  .form-footer__tip {
    display: none;
  }

  .form-footer__actions {
    justify-content: flex-end;
  }

  .priority-picker {
    flex-wrap: wrap;
  }
}
</style>
