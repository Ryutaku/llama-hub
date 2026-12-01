<script setup>
import { ref } from 'vue'
import { api } from '../api'
import { toast } from '../ui'
import AppButton from './AppButton.vue'
import AppModal from './AppModal.vue'

const emit = defineEmits(['close', 'changed'])

const oldPwd = ref('')
const newPwd = ref('')
const confirmPwd = ref('')
const error = ref('')
const busy = ref(false)

const FORM_ID = 'change-password-form'
const MIN_PASSWORD_LENGTH = 8

async function submit() {
  error.value = ''
  if (!oldPwd.value || !newPwd.value) {
    error.value = '请填写完整'
    return
  }
  if (newPwd.value.length < MIN_PASSWORD_LENGTH) {
    error.value = `新密码长度至少 ${MIN_PASSWORD_LENGTH} 位`
    return
  }
  if (newPwd.value !== confirmPwd.value) {
    error.value = '两次输入的新密码不一致'
    return
  }
  busy.value = true
  try {
    await api.changePassword(oldPwd.value, newPwd.value)
    toast('密码已修改，请重新登录', 'success')
    emit('changed')
  } catch (e) {
    error.value = e.message
  }
  busy.value = false
}
</script>

<template>
  <AppModal :open="true" title="修改密码" size="sm" @close="emit('close')">
    <form :id="FORM_ID" @submit.prevent="submit">
      <div class="space-y-3">
        <label class="block">
          <span class="field-label">旧密码</span>
          <input
            v-model="oldPwd"
            type="password"
            autocomplete="current-password"
            class="ui-input"
          />
        </label>
        <label class="block">
          <span class="field-label">新密码（至少 {{ MIN_PASSWORD_LENGTH }} 位）</span>
          <input
            v-model="newPwd"
            type="password"
            autocomplete="new-password"
            class="ui-input"
          />
        </label>
        <label class="block">
          <span class="field-label">确认新密码</span>
          <input
            v-model="confirmPwd"
            type="password"
            autocomplete="new-password"
            class="ui-input"
          />
        </label>
      </div>

      <p v-if="error" class="form-error" role="alert">{{ error }}</p>

      <!-- 保证在任意输入框按回车都能提交表单 -->
      <button type="submit" class="sr-only" tabindex="-1" aria-hidden="true">提交</button>
    </form>

    <template #footer>
      <AppButton variant="secondary" @click="emit('close')">取消</AppButton>
      <AppButton
        type="submit"
        :form="FORM_ID"
        variant="primary"
        :loading="busy"
        :disabled="busy"
      >确认修改</AppButton>
    </template>
  </AppModal>
</template>

<style scoped>
.field-label {
  display: block;
  margin-bottom: 6px;
  font-size: 12px;
  font-weight: 500;
  color: var(--text-secondary);
}

.form-error {
  margin-top: 12px;
  padding: 7px 10px;
  border: 1px solid var(--danger-border);
  border-radius: 8px;
  background: var(--danger-bg);
  color: var(--danger);
  font-size: 12px;
  line-height: 1.5;
}
</style>
