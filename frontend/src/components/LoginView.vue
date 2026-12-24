<script setup>
import { ref } from 'vue'
import { api } from '../api'
import { isDark, toggleTheme } from '../theme'
import AppButton from './AppButton.vue'
import BrandLogo from './BrandLogo.vue'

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
    title: '认证 / 限额 / 路由',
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
  { label: '多上游动态路由', icon: 'fa-solid fa-diagram-project' },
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
  <div class="grid min-h-screen text-ink lg:grid-cols-[1.12fr_0.88fr]">
    <!-- 左侧品牌与架构展示区（深青玉石墨光学舞台） -->
    <aside class="hero-stage relative hidden flex-col justify-between overflow-hidden border-r border-line px-10 py-10 text-[#f1f5f9] lg:flex xl:px-14 xl:py-12">
      <div class="hero-glow" aria-hidden="true"></div>
      <div class="hero-grid" aria-hidden="true"></div>

      <!-- 顶部品牌 -->
      <div class="relative z-10 flex items-center gap-3">
        <BrandLogo :size="36" />
        <span class="font-mono text-[16px] font-semibold tracking-tight text-white">llama-hub</span>
        <span class="rounded-full border border-[#5eead4]/25 bg-[#14b8a6]/12 px-2.5 py-0.5 text-[11px] font-medium text-[#99f6e4]">
          API Gateway
        </span>
      </div>

      <!-- 中部主视觉与架构卡片 -->
      <div class="relative z-10 my-auto max-w-[540px] py-10">
        <h1 class="text-[34px] font-semibold leading-[1.22] tracking-[-0.025em] text-white xl:text-[42px]">
          统一、可观测的<br />本地大模型 API 网关
        </h1>
        <p class="mt-4 text-[15px] leading-7 text-[#94a3b8]">
          兼容 OpenAI Chat 与 Responses 协议，集中调度多上游推理实例、管控团队 API Key 配额与实时调用观测。
        </p>

        <!-- 架构链路卡片 -->
        <div class="hero-arch-card mt-9 rounded-2xl border border-white/10 bg-white/[0.04] p-5">
          <div class="mb-4 flex items-center justify-between text-[11px] font-medium text-[#94a3b8]">
            <span>请求转发链路</span>
            <span class="rounded-full border border-[#2dd4bf]/25 bg-[#14b8a6]/12 px-2 py-0.5 font-mono text-[10.5px] text-[#5eead4]">
              HTTP / SSE
            </span>
          </div>

          <div class="grid grid-cols-[1fr_auto_1fr_auto_1fr] items-center gap-2">
            <template v-for="(node, idx) in GATEWAY_CHAIN" :key="node.role">
              <div
                class="rounded-xl border px-3 py-3.5 transition-colors"
                :class="node.highlight
                  ? 'border-[#2dd4bf]/45 bg-[#14b8a6]/14 shadow-[0_0_24px_-8px_rgba(45,212,191,0.45)]'
                  : 'border-white/10 bg-[#0b1318]/80'"
              >
                <div class="flex items-center gap-1.5 text-[11px] font-medium" :class="node.highlight ? 'text-[#5eead4]' : 'text-[#94a3b8]'">
                  <i :class="node.icon" class="text-[10px]" aria-hidden="true"></i>
                  <span class="truncate">{{ node.role }}</span>
                </div>
                <div class="mt-1.5 truncate font-mono text-[12px] font-medium text-white">{{ node.title }}</div>
              </div>
              <i
                v-if="idx < GATEWAY_CHAIN.length - 1"
                class="fa-solid fa-chevron-right text-[10px] text-[#5eead4]/60"
                aria-hidden="true"
              ></i>
            </template>
          </div>

          <div class="mt-4 flex flex-wrap gap-2 border-t border-white/10 pt-4">
            <span
              v-for="cap in CAPABILITIES"
              :key="cap.label"
              class="inline-flex items-center gap-1.5 rounded-full border border-white/10 bg-white/[0.045] px-3 py-1 text-[12px] text-[#e2e8f0]"
            >
              <i :class="cap.icon" class="text-[10px] text-[#2dd4bf]" aria-hidden="true"></i>
              {{ cap.label }}
            </span>
          </div>
        </div>
      </div>

      <!-- 底部协议注脚 -->
      <div class="relative z-10 flex flex-wrap items-center gap-3 text-[12px] text-[#64748b]">
        <span class="font-mono text-[#94a3b8]">OpenAI Compatible</span>
        <span class="h-1 w-1 rounded-full bg-[#2dd4bf]/60" aria-hidden="true"></span>
        <span class="font-mono">/v1/chat/completions</span>
        <span class="h-1 w-1 rounded-full bg-[#2dd4bf]/60" aria-hidden="true"></span>
        <span class="font-mono">/v1/responses</span>
      </div>
    </aside>

    <!-- 右侧登录工作区 -->
    <section class="login-stage relative flex min-h-screen flex-col justify-between px-6 py-8 sm:px-12">
      <!-- 顶部栏 -->
      <div class="flex items-center justify-between gap-3">
        <div class="flex items-center gap-2.5 lg:invisible">
          <BrandLogo :size="30" />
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

      <!-- 居中表单卡片 -->
      <div class="login-card ui-card mx-auto my-auto w-full max-w-[420px] px-7 py-9 sm:px-9">
        <div class="mb-1 inline-flex h-10 w-10 items-center justify-center rounded-xl bg-accent-soft text-accent lg:hidden">
          <i class="fa-solid fa-shield-halved text-[15px]" aria-hidden="true"></i>
        </div>
        <div class="mt-2 lg:mt-0">
          <h2 class="text-[26px] font-semibold tracking-[-0.025em] text-ink">登录控制台</h2>
          <p class="mt-1.5 text-[14px] text-ink-muted">输入管理员账号和密码进入网关控制台</p>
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

        <p class="mt-7 flex items-center justify-center gap-1.5 border-t border-line-subtle pt-5 text-[12px] text-ink-muted">
          <i class="fa-solid fa-shield-halved text-accent" aria-hidden="true"></i>
          <span>所有管理端敏感操作均写入审计日志</span>
        </p>
      </div>

      <!-- 底部留白平衡 -->
      <div class="h-4" aria-hidden="true"></div>
    </section>
  </div>
</template>

<style scoped>
.login-stage {
  background:
    radial-gradient(720px 440px at 90% 8%, var(--accent-soft), transparent 62%),
    radial-gradient(560px 380px at 8% 95%, var(--accent-secondary-soft), transparent 60%);
}

.login-card {
  position: relative;
  overflow: hidden;
  border-radius: 18px;
  box-shadow: var(--shadow-pop), var(--surface-edge);
}

.login-card::before {
  content: "";
  position: absolute;
  inset: 0 0 auto 0;
  height: 3px;
  background: linear-gradient(90deg, var(--accent), var(--accent-secondary));
  opacity: 0.85;
}

.hero-stage {
  background: linear-gradient(155deg, #0b161b 0%, #091318 48%, #0c1220 100%);
}

.hero-glow {
  position: absolute;
  inset: 0;
  pointer-events: none;
  background:
    radial-gradient(660px 440px at 14% 12%, rgba(20, 184, 166, 0.2), transparent 64%),
    radial-gradient(520px 380px at 88% 84%, rgba(99, 102, 241, 0.14), transparent 64%);
}

.hero-grid {
  position: absolute;
  inset: 0;
  pointer-events: none;
  background-image:
    linear-gradient(rgba(148, 163, 184, 0.06) 1px, transparent 1px),
    linear-gradient(90deg, rgba(148, 163, 184, 0.06) 1px, transparent 1px);
  background-size: 36px 36px;
  mask-image: radial-gradient(ellipse at 32% 40%, rgba(0, 0, 0, 0.72), transparent 76%);
  -webkit-mask-image: radial-gradient(ellipse at 32% 40%, rgba(0, 0, 0, 0.72), transparent 76%);
}

.hero-arch-card {
  backdrop-filter: blur(16px);
  -webkit-backdrop-filter: blur(16px);
  box-shadow: 0 24px 54px -24px rgba(0, 0, 0, 0.65), inset 0 1px 0 rgba(255, 255, 255, 0.08);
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
