<script setup>
import { ref } from 'vue'
import { api } from '../api'
import { isDark, toggleTheme } from '../theme'
import AppButton from './AppButton.vue'

const emit = defineEmits(['success'])

const LOCK_MINUTES = 5

const GATEWAY_CHAIN = [
  {
    role: 'Client',
    title: 'Bearer Key',
    icon: 'fa-solid fa-terminal'
  },
  {
    role: 'llama-hub',
    title: '认证 · 限额 · 观测',
    icon: 'fa-solid fa-bolt-lightning',
    highlight: true
  },
  {
    role: 'Upstream LLM',
    title: '/v1/* 流式透传',
    icon: 'fa-solid fa-microchip'
  }
]

const CAPABILITIES = [
  { label: 'API Key 与配额管控', icon: 'fa-solid fa-key' },
  { label: 'SSE 实时流式透传', icon: 'fa-solid fa-wave-square' },
  { label: 'Token 与缓存命中观测', icon: 'fa-solid fa-chart-line' }
]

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
  <div class="grid min-h-screen bg-canvas text-ink lg:grid-cols-[1.15fr_0.85fr]">
    <!-- 左侧品牌与架构展示区 -->
    <aside class="hero-stage relative hidden flex-col justify-between overflow-hidden border-r border-line px-10 py-10 text-[#f3f4f6] lg:flex xl:px-14 xl:py-12">
      <div class="hero-glow" aria-hidden="true"></div>
      <div class="hero-dots" aria-hidden="true"></div>

      <!-- 顶部品牌 -->
      <div class="relative z-10 flex items-center gap-3">
        <span class="hero-brand-mark">
          <i class="fa-solid fa-bolt-lightning" aria-hidden="true"></i>
        </span>
        <span class="font-mono text-[16px] font-semibold tracking-tight text-white">llama-hub</span>
        <span class="rounded-md border border-white/15 bg-white/[0.06] px-2 py-0.5 text-[10px] font-medium tracking-[0.14em] text-[#a1a8b8]">
          API GATEWAY
        </span>
      </div>

      <!-- 中部主视觉与架构卡片 -->
      <div class="relative z-10 my-auto max-w-[540px] py-10">
        <h1 class="text-[34px] font-semibold leading-[1.2] tracking-tight text-white xl:text-[40px]">
          统一、可观测的<br />本地大模型 API 网关
        </h1>
        <p class="mt-4 text-[15px] leading-7 text-[#a1a8b8]">
          兼容 OpenAI Chat 与 Responses 协议，集中管理团队 API Key、配额限流与实时调用观测。
        </p>

        <!-- 架构链路卡片 -->
        <div class="hero-arch-card mt-8 rounded-2xl border border-white/10 bg-white/[0.03] p-5">
          <div class="mb-4 flex items-center justify-between text-[11px] font-medium uppercase tracking-[0.08em] text-[#788092]">
            <span>Gateway Request Pipeline</span>
            <span class="font-mono text-[#60a5fa]">HTTP / SSE</span>
          </div>

          <div class="grid grid-cols-[1fr_auto_1fr_auto_1fr] items-center gap-2">
            <template v-for="(node, idx) in GATEWAY_CHAIN" :key="node.role">
              <div
                class="rounded-xl border px-3 py-3 transition-colors"
                :class="node.highlight
                  ? 'border-[#60a5fa]/40 bg-[#60a5fa]/10'
                  : 'border-white/10 bg-[#131722]/90'"
              >
                <div class="flex items-center gap-1.5 text-[11px] font-medium" :class="node.highlight ? 'text-[#93c5fd]' : 'text-[#a1a8b8]'">
                  <i :class="node.icon" class="text-[10px]" aria-hidden="true"></i>
                  <span class="truncate">{{ node.role }}</span>
                </div>
                <div class="mt-1.5 truncate font-mono text-[12px] font-medium text-white">{{ node.title }}</div>
              </div>
              <i
                v-if="idx < GATEWAY_CHAIN.length - 1"
                class="fa-solid fa-arrow-right text-[11px] text-[#5c6475]"
                aria-hidden="true"
              ></i>
            </template>
          </div>

          <div class="mt-4 flex flex-wrap gap-2 border-t border-white/10 pt-4">
            <span
              v-for="cap in CAPABILITIES"
              :key="cap.label"
              class="inline-flex items-center gap-1.5 rounded-full border border-white/10 bg-white/[0.04] px-3 py-1 text-[12px] text-[#d1d5db]"
            >
              <i :class="cap.icon" class="text-[10px] text-[#60a5fa]" aria-hidden="true"></i>
              {{ cap.label }}
            </span>
          </div>
        </div>
      </div>

      <!-- 底部协议注脚 -->
      <div class="relative z-10 flex flex-wrap items-center justify-between gap-2 text-[12px] text-[#788092]">
        <span class="font-mono">OpenAI Compatible · /v1/chat/completions · /v1/responses</span>
      </div>
    </aside>

    <!-- 右侧舒展登录工作区 -->
    <section class="relative flex min-h-screen flex-col justify-between bg-canvas px-6 py-8 sm:px-12">
      <!-- 顶部栏 -->
      <div class="flex items-center justify-between gap-3">
        <div class="flex items-center gap-2.5 lg:invisible">
          <span class="mobile-brand-mark">
            <i class="fa-solid fa-bolt-lightning" aria-hidden="true"></i>
          </span>
          <span class="font-mono text-[15px] font-semibold tracking-tight text-ink">llama-hub</span>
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
      </div>

      <!-- 居中表单容器 -->
      <div class="mx-auto my-auto w-full max-w-[420px] py-8">
        <div>
          <h2 class="text-[26px] font-semibold tracking-tight text-ink">登录控制台</h2>
          <p class="mt-1.5 text-[14px] text-ink-muted">请输入管理员账号和密码以继续</p>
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
          >{{ loading ? '登录中…' : '登 录' }}</AppButton>
        </form>

        <p class="mt-7 flex items-center justify-center gap-1.5 text-[12px] text-ink-muted">
          <i class="fa-solid fa-shield-halved" aria-hidden="true"></i>
          <span>所有管理操作均记录审计日志</span>
        </p>
      </div>

      <!-- 底部留白平衡 -->
      <div class="h-4" aria-hidden="true"></div>
    </section>
  </div>
</template>

<style scoped>
.hero-stage {
  background-color: #0d1017;
}

.hero-glow {
  position: absolute;
  inset: 0;
  pointer-events: none;
  background:
    radial-gradient(640px 420px at 18% 12%, rgba(59, 130, 246, 0.16), transparent 65%),
    radial-gradient(520px 360px at 85% 88%, rgba(37, 99, 235, 0.1), transparent 65%);
}

.hero-dots {
  position: absolute;
  inset: 0;
  pointer-events: none;
  background-image: radial-gradient(rgba(255, 255, 255, 0.08) 1px, transparent 1px);
  background-size: 24px 24px;
  mask-image: linear-gradient(180deg, rgba(0, 0, 0, 0.75), rgba(0, 0, 0, 0.2) 70%, transparent);
  -webkit-mask-image: linear-gradient(180deg, rgba(0, 0, 0, 0.75), rgba(0, 0, 0, 0.2) 70%, transparent);
}

.hero-brand-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  flex: 0 0 auto;
  border-radius: 10px;
  background: #ffffff;
  color: #0d1017;
  font-size: 15px;
}

.mobile-brand-mark {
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

.hero-arch-card {
  backdrop-filter: blur(8px);
}

.theme-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 32px;
  padding: 0 12px;
  border: 1px solid var(--border-default);
  border-radius: 9999px;
  background: var(--bg-surface);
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
  border-radius: 6px;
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
