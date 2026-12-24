<script setup>
import { ref } from 'vue'
import { api } from '../api'
import { isDark, toggleTheme } from '../theme'
import AppButton from './AppButton.vue'
import BrandLogo from './BrandLogo.vue'

const emit = defineEmits(['success'])

const LOCK_MINUTES = 5

const username = ref('admin')
const password = ref('')
const showPassword = ref(false)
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
  <main class="login-stage relative flex min-h-screen flex-col px-4 py-6 sm:px-10">
    <svg class="route-lines" viewBox="0 0 1440 560" preserveAspectRatio="none" fill="none" aria-hidden="true">
      <path v-for="n in 15" :key="n"
        :d="`M0 ${90 + n * 25} C330 ${110 + n * 30} 320 280 720 280 S1100 ${520 - n * 34} 1440 ${480 - n * 27}`"
        stroke="currentColor" stroke-width="1.2" />
    </svg>
    <header class="relative flex items-center justify-between">
      <div class="flex items-center gap-2.5">
        <BrandLogo :size="32" />
        <span class="text-lg font-semibold tracking-tight">llama-hub</span>
      </div>
      <button
        type="button"
        class="theme-pill"
        :aria-label="isDark ? '切换到浅色主题' : '切换到深色主题'"
        :title="isDark ? '切换到浅色主题' : '切换到深色主题'"
        @click="toggleTheme"
      >
        <i :class="isDark ? 'fa-solid fa-sun' : 'fa-solid fa-moon'" aria-hidden="true"></i>
        <span>{{ isDark ? '浅色' : '深色' }}</span>
      </button>
    </header>

    <section class="login-card ui-card relative mx-auto my-auto w-full max-w-[420px] px-6 py-9 sm:px-10">
      <div class="text-center">
        <BrandLogo :size="46" class="mx-auto mb-5" />
        <h1 class="text-2xl font-semibold tracking-tight">登录网关控制台</h1>
        <p class="mt-2 text-sm text-ink-muted">使用管理员账号登录 llama-hub</p>
      </div>

      <form class="mt-8 space-y-5" @submit.prevent="submit">
        <label class="block">
          <span class="field-label">用户名</span>
          <div class="relative">
            <i class="fa-regular fa-user field-prefix-icon" aria-hidden="true"></i>
            <input
              v-model="username"
              type="text"
              autocomplete="username"
              placeholder="请输入用户名"
              class="ui-input login-input"
            />
          </div>
        </label>

        <label class="block">
          <span class="field-label">密码</span>
          <div class="relative">
            <i class="fa-solid fa-lock field-prefix-icon" aria-hidden="true"></i>
            <input
              v-model="password"
              :type="showPassword ? 'text' : 'password'"
              autocomplete="current-password"
              placeholder="请输入密码"
              class="ui-input login-input login-input--pwd"
            />
            <button
              type="button"
              class="pwd-toggle"
              :aria-label="showPassword ? '隐藏密码' : '显示密码'"
              :title="showPassword ? '隐藏密码' : '显示密码'"
              @click="showPassword = !showPassword"
            >
              <i :class="showPassword ? 'fa-regular fa-eye-slash' : 'fa-regular fa-eye'" aria-hidden="true"></i>
            </button>
          </div>
        </label>

        <p v-if="error" class="login-alert login-alert--error" role="alert">
          <i class="fa-solid fa-circle-exclamation" aria-hidden="true"></i>
          <span>{{ error }}</span>
        </p>
        <p v-if="locked" class="login-alert login-alert--warn">
          <i class="fa-solid fa-lock" aria-hidden="true"></i>
          <span>账号已锁定，请 {{ LOCK_MINUTES }} 分钟后重试</span>
        </p>

        <AppButton
          type="submit"
          variant="primary"
          size="lg"
          block
          class="login-submit"
          :loading="loading"
          :disabled="loading"
        >{{ loading ? '登录中…' : '登录' }}</AppButton>
      </form>

      <p class="mt-7 flex items-center justify-center gap-1.5 border-t border-line-subtle pt-5 text-[12px] text-ink-muted">
        <i class="fa-solid fa-shield-halved text-accent" aria-hidden="true"></i>
        <span>所有管理端敏感操作均写入审计日志</span>
      </p>
    </section>
    <div class="h-8" aria-hidden="true"></div>
  </main>
</template>

<style scoped>
.login-stage {
  gap: 2rem;
  background: radial-gradient(ellipse at 50% 60%, var(--accent-soft), transparent 66%);
}

.route-lines {
  position: absolute;
  inset: 20% 0;
  width: 100%;
  height: 60%;
  color: var(--accent);
  opacity: 0.14;
  pointer-events: none;
}

.login-card {
  background: var(--surface-glass-strong);
  border-radius: 20px;
  box-shadow: 0 24px 70px -24px var(--border-strong), var(--surface-edge);
}

.theme-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 33px;
  padding: 0 13px;
  border: 1px solid var(--border-default);
  border-radius: 9999px;
  background: var(--surface-glass-strong);
  backdrop-filter: var(--glass-blur);
  -webkit-backdrop-filter: var(--glass-blur);
  box-shadow: var(--surface-edge);
  color: var(--text-secondary);
  font-size: 12px;
  font-weight: 500;
  cursor: pointer;
}

.theme-pill:hover {
  background: var(--bg-hover);
  color: var(--text-primary);
  border-color: var(--border-strong);
}

.field-label {
  display: block;
  margin-bottom: 8px;
  font-size: 13px;
  font-weight: 500;
  color: var(--text-secondary);
}

.field-prefix-icon {
  position: absolute;
  top: 50%;
  left: 14px;
  transform: translateY(-50%);
  font-size: 13px;
  color: var(--text-muted);
  pointer-events: none;
}

.login-input {
  height: 44px;
  padding-left: 40px;
  padding-right: 14px;
  font-size: 14px;
  border-radius: 10px;
}

.login-input--pwd {
  padding-right: 42px;
}

.pwd-toggle {
  position: absolute;
  top: 50%;
  right: 8px;
  transform: translateY(-50%);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  border: 0;
  border-radius: 7px;
  background: transparent;
  color: var(--text-muted);
  font-size: 13px;
  cursor: pointer;
}

.pwd-toggle:hover {
  background: var(--bg-hover);
  color: var(--text-primary);
}

.login-alert {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 10px 12px;
  border-radius: 10px;
  font-size: 13px;
  line-height: 1.5;
}

.login-alert i {
  margin-top: 2px;
  flex: 0 0 auto;
}

.login-alert--error {
  border: 1px solid var(--danger-border);
  background: var(--danger-bg);
  color: var(--danger);
}

.login-alert--warn {
  border: 1px solid var(--warning-border);
  background: var(--warning-bg);
  color: var(--warning);
}

.login-submit {
  height: 44px;
  font-size: 14px;
  border-radius: 10px;
}
</style>
