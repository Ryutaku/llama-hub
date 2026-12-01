<script setup>
import { ref } from 'vue'
import { api } from '../api'
import { isDark, toggleTheme } from '../theme'
import AppButton from './AppButton.vue'

const emit = defineEmits(['success'])

const username = ref('admin')
const password = ref('')
const error = ref('')
const locked = ref(false)
const loading = ref(false)

async function submit() {
  error.value = ''
  loading.value = true
  try {
    const r = await api.login(username.value, password.value)
    if (r.ok) {
      emit('success', r.username)
    } else {
      error.value = r.error || '登录失败'
      locked.value = !!r.locked
    }
  } catch (e) {
    error.value = e.message
  }
  loading.value = false
}
</script>

<template>
  <div class="relative flex min-h-screen items-center justify-center bg-canvas px-4 py-10 text-ink">
    <button
      type="button"
      class="theme-toggle"
      :aria-label="isDark ? '切换到浅色主题' : '切换到深色主题'"
      :title="isDark ? '切换到浅色主题' : '切换到深色主题'"
      @click="toggleTheme"
    >
      <i :class="isDark ? 'fa-solid fa-sun' : 'fa-solid fa-moon'" aria-hidden="true"></i>
    </button>

    <div class="w-full max-w-[380px]">
      <div class="ui-card px-7 py-8">
        <div class="mb-6 flex items-center gap-2.5">
          <span class="brand-mark">
            <i class="fa-solid fa-bolt-lightning" aria-hidden="true"></i>
          </span>
          <div class="min-w-0">
            <h1 class="text-[15px] font-semibold leading-tight tracking-tight">llama-hub</h1>
            <p class="mt-0.5 text-[11px] leading-tight text-ink-muted">OpenAI 兼容 API 网关 · 管理控制台</p>
          </div>
        </div>

        <form class="space-y-3.5" @submit.prevent="submit">
          <label class="block">
            <span class="field-label">用户名</span>
            <input
              v-model="username"
              type="text"
              autocomplete="username"
              placeholder="请输入用户名"
              class="ui-input"
            />
          </label>
          <label class="block">
            <span class="field-label">密码</span>
            <input
              v-model="password"
              type="password"
              autocomplete="current-password"
              placeholder="请输入密码"
              class="ui-input"
            />
          </label>

          <p v-if="error" class="login-error" role="alert">
            <i class="fa-solid fa-circle-exclamation" aria-hidden="true"></i>
            <span>{{ error }}</span>
          </p>
          <p v-if="locked" class="login-locked">
            <i class="fa-solid fa-lock" aria-hidden="true"></i>
            <span>账号已锁定，请 5 分钟后重试</span>
          </p>

          <AppButton
            type="submit"
            variant="primary"
            size="lg"
            block
            :loading="loading"
            :disabled="loading"
          >{{ loading ? '登录中…' : '登录' }}</AppButton>
        </form>
      </div>

      <p class="mt-4 text-center text-[11px] leading-5 text-ink-muted">
        <i class="fa-solid fa-shield-halved mr-1" aria-hidden="true"></i>
        所有管理操作均记录审计日志
      </p>
    </div>
  </div>
</template>

<style scoped>
.theme-toggle {
  position: absolute;
  top: 16px;
  right: 16px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border: 1px solid var(--border-default);
  border-radius: 8px;
  background: var(--bg-surface);
  color: var(--text-secondary);
  font-size: 12px;
  cursor: pointer;
}

.theme-toggle:hover {
  background: var(--bg-hover);
  color: var(--text-primary);
  border-color: var(--border-strong);
}

.brand-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  flex: 0 0 auto;
  border-radius: 8px;
  background: var(--btn-primary-bg);
  color: var(--btn-primary-fg);
  font-size: 13px;
}

.field-label {
  display: block;
  margin-bottom: 6px;
  font-size: 12px;
  font-weight: 500;
  color: var(--text-secondary);
}

.login-error,
.login-locked {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  padding: 7px 10px;
  border-radius: 8px;
  font-size: 12px;
  line-height: 1.5;
}

.login-error {
  border: 1px solid var(--danger-border);
  background: var(--danger-bg);
  color: var(--danger);
}

.login-locked {
  border: 1px solid var(--warning-border);
  background: var(--warning-bg);
  color: var(--warning);
}

.login-error i,
.login-locked i {
  margin-top: 1px;
  flex: 0 0 auto;
}
</style>
